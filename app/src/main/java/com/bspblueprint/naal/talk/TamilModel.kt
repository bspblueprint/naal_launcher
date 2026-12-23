package com.bspblueprint.naal.talk

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.app.ActivityManager
import android.content.Context
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.FloatBuffer

/**
 * Turns spoken Tamil into words inside the app, without the internet. The model (IndicConformer by AI4Bharat) comes in the APK
 * and is unpacked once. It takes about 250 MB of memory, so it is loaded when he is tapped and dropped a minute later.
 */
object TamilModel {
    private const val FILE = "tamil-1.onnx"
    private const val SIZE = 137_677_605L
    private const val BLANK = 256
    private const val KEEP = 60_000L
    private const val NEEDS = 400L * 1024 * 1024

    private val one = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var session: OrtSession? = null
    private var tokens: List<String> = emptyList()
    private var leaving: Job? = null

    /** False when loading it could make the phone close other apps. */
    fun fits(context: Context): Boolean = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.let { !it.lowMemory && it.availMem > NEEDS }

    /** Gets it ready ahead of time, so that the answer isn't held up. */
    fun warm(context: Context) { if (session != null || fits(context)) scope.launch { one.withLock { runCatching { load(context.applicationContext) }.onFailure { Log.w("Naal", "the Tamil model didn't load", it) } }; leave() } }

    /** The words in [sound], which is 16 kHz, from -1 to 1. Empty if there were none. */
    suspend fun words(context: Context, sound: FloatArray): String = withContext(Dispatchers.Default) {
        val text = one.withLock {
            val s = load(context.applicationContext)
            val start = SystemClock.elapsedRealtime()
            hear(s, sound).also { Log.d("Naal", "heard ${sound.size / 16} ms of sound in ${SystemClock.elapsedRealtime() - start} ms") }
        }
        leave()
        text
    }

    private fun hear(s: OrtSession, sound: FloatArray): String {
        val n = Mel.frames(sound.size)
        if (n < 10) return ""
        val env = OrtEnvironment.getEnvironment()
        return OnnxTensor.createTensor(env, FloatBuffer.wrap(Mel.of(sound)), longArrayOf(1, Mel.BANDS.toLong(), n.toLong())).use { mel ->
            OnnxTensor.createTensor(env, longArrayOf(n.toLong())).use { length ->
                s.run(mapOf("audio_signal" to mel, "length" to length)).use { r ->
                    val t = r[0] as OnnxTensor
                    val b = t.floatBuffer
                    read(FloatArray(b.remaining()).also(b::get), t.info.shape[2].toInt(), tokens)
                }
            }
        }
    }

    /** The likeliest piece of a word at each moment; the same one twice running counts once. */
    fun read(chances: FloatArray, width: Int, tokens: List<String>): String {
        val out = StringBuilder()
        var last = BLANK
        for (t in 0 until chances.size / width) {
            var best = 0
            for (i in 1 until width) if (chances[t * width + i] > chances[t * width + best]) best = i
            if (best != last && best != BLANK) out.append(tokens[best])
            last = best
        }
        return out.toString().replace('▁', ' ').trim()
    }

    private fun load(app: Context): OrtSession = session ?: run {
        val start = SystemClock.elapsedRealtime()
        val file = File(app.noBackupFilesDir, FILE)
        if (file.length() != SIZE) {
            val part = File(app.noBackupFilesDir, "$FILE.part")
            app.assets.open("tamil/tamil.onnx").use { from -> part.outputStream().use { from.copyTo(it, 1 shl 16) } }
            check(part.length() == SIZE && part.renameTo(file)) { "the Tamil model couldn't be unpacked" }
        }
        tokens = app.assets.open("tamil/tokens.txt").bufferedReader().readLines().filter { it.isNotBlank() }.map { it.substringBeforeLast(' ') }
        // the two fast cores of a phone like this do better alone
        val options = OrtSession.SessionOptions().apply { setIntraOpNumThreads(2); setCPUArenaAllocator(false); setMemoryPatternOptimization(false) }
        OrtEnvironment.getEnvironment().createSession(file.path, options).also { session = it; hear(it, FloatArray(8000)); Log.d("Naal", "the Tamil model is ready after ${SystemClock.elapsedRealtime() - start} ms") }
    }

    private fun leave() {
        leaving?.cancel()
        leaving = scope.launch { delay(KEEP); one.withLock { session?.close(); session = null } }
    }

    /** Lets go of the memory at once. */
    fun drop() { leaving?.cancel(); scope.launch { one.withLock { session?.close(); session = null } } }
}
