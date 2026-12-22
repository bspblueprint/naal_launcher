package com.bspblueprint.naal.talk

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** What came of listening once. */
sealed interface Heard {
    data class Words(val text: String) : Heard
    data object Nothing : Heard
    /** The phone has no speech-to-text, or not this language offline. */
    data class Problem(val message: String) : Heard
}

/** The phone's own speech-to-text. It runs only after he is tapped, and stops after one sentence. */
class Ear(private val context: Context) {
    val available get() = SpeechRecognizer.isRecognitionAvailable(context)

    suspend fun listen(tamil: Boolean, soFar: (String) -> Unit): Heard {
        if (!available) return Heard.Problem("This phone has no speech-to-text app. Tap a question instead.")
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        try {
            return suspendCancellableCoroutine { c ->
                r.setRecognitionListener(Listener(c, tamil, soFar))
                r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (tamil) "ta-IN" else "en-IN")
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

    private class Listener(private val c: CancellableContinuation<Heard>, private val tamil: Boolean, private val soFar: (String) -> Unit) : RecognitionListener {
        private fun end(h: Heard) { if (c.isActive) c.resume(h) }
        private fun best(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
        override fun onResults(b: Bundle?) = best(b).let { end(if (it.isEmpty()) Heard.Nothing else Heard.Words(it)) }
        override fun onPartialResults(b: Bundle?) = best(b).let { if (it.isNotEmpty()) soFar(it) }
        override fun onError(error: Int) = end(
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT, SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> Heard.Nothing
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> Heard.Problem("The microphone isn’t allowed for speech-to-text. Tap a question instead.")
                else -> Heard.Problem("Offline ${if (tamil) "Tamil" else "English (India)"} isn’t on this phone yet. Add it in the Google app: Settings, Voice, Offline speech recognition.")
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
