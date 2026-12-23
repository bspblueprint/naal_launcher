package com.bspblueprint.naal.scene

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.bspblueprint.naal.calendar.TamilCalendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.time.LocalDate
import java.util.Locale
import kotlin.coroutines.resume

/** The picture for one part of one day, and a small upside-down copy that sits blurred behind the apps. */
class Scene(val date: LocalDate, val part: Int, val image: ImageBitmap, val reflection: ImageBitmap)

/**
 * Paints the street with the design's own drawing code. A hidden web view is opened for about a second, the finished
 * picture is kept as a file, and the web view is closed. So each picture is drawn once, and then it is only an image.
 */
class ScenePainter(private val context: Context) {
    private val dir = File(context.cacheDir, "scenes")
    private val one = Mutex()

    /** [scale] is pixels for each of the picture's 1000 x 551 units. */
    suspend fun get(date: LocalDate, part: Int, scale: Float): Scene? = one.withLock {
        val file = File(dir, "$VERSION-$date-$part-${(scale * 10).toInt()}.webp")
        val found = withContext(Dispatchers.IO) { read(file) } ?: run {
            val data = withTimeoutOrNull(25_000) { paint(date, part, scale) }.orEmpty()
            withContext(Dispatchers.IO) {
                if (data.isNotEmpty()) runCatching {
                    dir.mkdirs()
                    file.writeBytes(Base64.decode(data.substringAfter(','), Base64.DEFAULT))
                    dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(12)?.forEach { it.delete() }
                }
                read(file)
            }
        }
        found?.let { (image, small) -> Scene(date, part, image, small) }
    }

    private fun read(file: File): Pair<ImageBitmap, ImageBitmap>? {
        if (!file.exists()) return null
        val b = BitmapFactory.decodeFile(file.path) ?: return null
        val tiny = Bitmap.createScaledBitmap(b, 32, 18, true)
        val flipped = Bitmap.createBitmap(tiny, 0, 0, 32, 18, Matrix().apply { postScale(1f, -1f) }, true)
        val soft = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(flipped, 96, 54, true), 288, 162, true)
        return b.asImageBitmap() to soft.asImageBitmap()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun paint(date: LocalDate, part: Int, scale: Float): String = withContext(Dispatchers.Main) {
        val tamil = TamilCalendar.tamil(date)
        val order = "naal.paint({z:%d,t:%d,m:%d,d:%d,fest:'%s',muh:%b,k:%.2f});0".format(
            Locale.ROOT, part, date.toEpochDay() * 86_400_000L, tamil.month, tamil.day, TamilCalendar.festivalScene(date), TamilCalendar.isMuhurtham(date), scale,
        )
        var web: WebView? = null
        try {
            suspendCancellableCoroutine { c ->
                val main = Handler(Looper.getMainLooper())
                fun end(s: String) { main.post { if (c.isActive) c.resume(s) } }
                val w = runCatching { WebView(context) }.getOrNull()
                if (w == null) { end(""); return@suspendCancellableCoroutine }
                web = w
                w.settings.javaScriptEnabled = true
                w.setBackgroundColor(Color.TRANSPARENT)
                w.addJavascriptInterface(object { @JavascriptInterface fun painted(s: String) = end(s) }, "Naal")
                w.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String?) { view.evaluateJavascript(order, null) }
                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail?): Boolean { end(""); return true }
                }
                w.loadUrl("file:///android_asset/scene/index.html")
            }
        } finally {
            web?.destroy()
        }
    }

    private companion object { const val VERSION = 1 }
}
