package com.bspblueprint.naal.talk

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Naal's own Tamil voices: everything he, akka and thatha say in Tamil, recorded ahead of time. See tools/voices. */
class Recorded(private val context: Context) {
    /** Where a recording lies: a stretch of one of the files voice/<file>.pak. */
    class Clip(val file: String, val from: Long, val length: Long)

    private val clips: Map<String, Clip> by lazy {
        runCatching { context.assets.open("voice/index.tsv").bufferedReader().useLines { index(it) } }.getOrDefault(emptyMap())
    }

    val any get() = clips.isNotEmpty()

    /** The recordings that make up this line, each with the silence after it, or null if some of it was never recorded. */
    fun find(who: Who, text: String): List<Pair<Clip, Int>>? = find(clips, who, text)

    /** Plays the recordings one after another and returns when the last can no longer be heard. [sound] is told what is heard and when. */
    suspend fun play(list: List<Pair<Clip, Int>>, sound: Sound, begun: () -> Unit) = withContext(Dispatchers.IO) {
        var track: AudioTrack? = null
        var frames = 0L
        try {
            var next = async { decode(list[0].first) }
            for ((i, piece) in list.withIndex()) {
                val (pcm, rate) = next.await()
                val pause = piece.second
                // the next piece is made ready while this one plays, so that no gap is heard between them
                if (i + 1 < list.size) next = async { decode(list[i + 1].first) }
                val t = track ?: open(rate).also { track = it; sound.format(rate, 1, true) }
                val bytes = pcm + ByteArray(rate * pause / 1000 * 2)
                sound.add(bytes)
                var at = 0
                while (at < bytes.size) {
                    ensureActive()
                    val n = t.write(bytes, at, minOf(rate / 5, bytes.size - at), AudioTrack.WRITE_BLOCKING)
                    check(n > 0) { "the sound stopped with error $n" }
                    if (frames == 0L) { t.play(); sound.started(SystemClock.elapsedRealtime()); begun() }
                    at += n
                    frames += n / 2
                }
            }
            track?.let { t ->
                // after stop() it still plays what it was given, but its position can no longer be relied on
                val left = (frames - t.playbackHeadPosition).coerceIn(0, t.sampleRate * 3L)
                t.stop()
                delay(left * 1000 / t.sampleRate)
            }
        } finally {
            track?.runCatching { pause(); flush() }
            track?.release()
        }
    }

    private fun open(rate: Int): AudioTrack {
        val format = AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
        val use = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
        val size = maxOf(rate / 2 * 2, AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT))
        return AudioTrack.Builder().setAudioAttributes(use).setAudioFormat(format).setBufferSizeInBytes(size).setTransferMode(AudioTrack.MODE_STREAM).build()
    }

    /** One recording as 16-bit sound, and its rate. */
    private suspend fun decode(clip: Clip): Pair<ByteArray, Int> {
        val from = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            context.assets.openFd("voice/${clip.file}.pak").use { from.setDataSource(it.fileDescriptor, it.startOffset + clip.from, clip.length) }
            val format = from.getTrackFormat(0)
            from.selectTrack(0)
            val c = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!).also { codec = it }
            c.configure(format, null, null, 0)
            c.start()
            val out = ByteArrayOutputStream()
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = 1
            val info = MediaCodec.BufferInfo()
            var fed = false
            while (true) {
                currentCoroutineContext().ensureActive()
                if (!fed) {
                    val i = c.dequeueInputBuffer(5000)
                    if (i >= 0) {
                        val n = from.readSampleData(c.getInputBuffer(i)!!, 0)
                        fed = n < 0
                        c.queueInputBuffer(i, 0, maxOf(n, 0), maxOf(from.sampleTime, 0), if (fed) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                        from.advance()
                    }
                }
                val o = c.dequeueOutputBuffer(info, 5000)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { rate = c.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE); channels = c.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }
                if (o < 0) continue
                val part = ByteArray(info.size)
                c.getOutputBuffer(o)!!.apply { position(info.offset); get(part) }
                out.write(part)
                c.releaseOutputBuffer(o, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
            val all = out.toByteArray()
            return (if (channels == 1) all else ByteArray(all.size / channels / 2 * 2) { all[it / 2 * channels * 2 + it % 2] }) to rate
        } finally {
            codec?.runCatching { stop() }
            codec?.release()
            from.release()
        }
    }

    companion object {
        /** Each line: who/key, file, start and length. */
        fun index(lines: Sequence<String>): Map<String, Clip> = lines.map { it.split("\t") }.filter { it.size == 4 }.associate { it[0] to Clip(it[1], it[2].toLong(), it[3].toLong()) }

        fun find(clips: Map<String, Clip>, who: Who, text: String): List<Pair<Clip, Int>>? {
            fun one(piece: String) = clips["$who/${Script.key(piece)}"]?.let { it to Script.pauseAfter(piece) }
            one(text)?.let { return listOf(it) }
            return Script.pieces(text).map { one(it) ?: return null }
        }
    }
}
