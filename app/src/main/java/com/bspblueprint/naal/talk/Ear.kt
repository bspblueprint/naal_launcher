package com.bspblueprint.naal.talk

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/** What came of listening once. */
sealed interface Heard {
    data class Words(val text: String) : Heard
    data object Nothing : Heard
    /** The phone has no speech-to-text, or not this language offline. */
    data class Problem(val message: String) : Heard
}

/** Listens for one sentence, only after he is tapped: Tamil inside the app, English with the phone's own speech-to-text. */
class Ear(private val context: Context) {
    val available get() = SpeechRecognizer.isRecognitionAvailable(context)

    suspend fun listen(tamil: Boolean, soFar: (String) -> Unit): Heard = if (tamil) tamil(soFar) else english(soFar)

    /** Everything happens on this phone, and the sound is kept nowhere. */
    @SuppressLint("MissingPermission") // asked for before he listens; without it the microphone doesn't start
    private suspend fun tamil(soFar: (String) -> Unit): Heard {
        if (!TamilModel.fits(context)) return Heard.Problem("The phone is short of memory just now. Tap a question instead.")
        TamilModel.warm(context)
        val sentence = Sentence()
        val opened = withContext(Dispatchers.IO) {
            val size = maxOf(AudioRecord.getMinBufferSize(Mel.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT), Mel.RATE)
            val mic = runCatching { AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, Mel.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size) }.getOrNull()
            try {
                if (mic?.state != AudioRecord.STATE_INITIALIZED) return@withContext false
                mic.startRecording()
                if (mic.recordingState != AudioRecord.RECORDSTATE_RECORDING) return@withContext false
                val piece = ShortArray(Sentence.PIECE)
                while (sentence.state == Sentence.State.WAITING || sentence.state == Sentence.State.SPEAKING) {
                    ensureActive()
                    val n = mic.read(piece, 0, piece.size)
                    if (n < 0) return@withContext false
                    sentence.add(piece, n)
                }
                true
            } finally {
                runCatching { mic?.stop() }
                mic?.release()
            }
        }
        if (!opened) return Heard.Problem("The microphone is busy or not allowed. Tap a question instead.")
        if (sentence.state == Sentence.State.NOTHING) return Heard.Nothing
        soFar("…")
        val words = try { TamilModel.words(context, sentence.sound()) } catch (e: CancellationException) { throw e } catch (e: Exception) {
            Log.w("Naal", "the Tamil model failed", e)
            return Heard.Problem("Tamil listening didn’t start. Tap a question instead.")
        }
        return if (words.isEmpty()) Heard.Nothing else Heard.Words(words)
    }

    private suspend fun english(soFar: (String) -> Unit): Heard {
        if (!available) return Heard.Problem("This phone has no speech-to-text app. Tap a question instead.")
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        try {
            return suspendCancellableCoroutine { c ->
                r.setRecognitionListener(Listener(c, soFar))
                r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                })
            }
        } finally {
            runCatching { r.cancel() }
            runCatching { r.destroy() }
        }
    }

    private class Listener(private val c: CancellableContinuation<Heard>, private val soFar: (String) -> Unit) : RecognitionListener {
        private fun end(h: Heard) { if (c.isActive) c.resume(h) }
        private fun best(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
        override fun onResults(b: Bundle?) = best(b).let { end(if (it.isEmpty()) Heard.Nothing else Heard.Words(it)) }
        override fun onPartialResults(b: Bundle?) = best(b).let { if (it.isNotEmpty()) soFar(it) }
        override fun onError(error: Int) = end(
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT, SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> Heard.Nothing
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> Heard.Problem("The microphone isn’t allowed for speech-to-text. Tap a question instead.")
                else -> Heard.Problem("This phone can’t listen in English without the internet. Tap a question instead.")
            },
        )
        override fun onReadyForSpeech(b: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(v: Float) = Unit
        override fun onBufferReceived(b: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(t: Int, b: Bundle?) = Unit
    }
}
