package com.bspblueprint.naal.lock

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.hardware.display.DisplayManager
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidColorFilter
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.PathParser
import com.bspblueprint.naal.R
import com.bspblueprint.naal.Store
import com.bspblueprint.naal.calendar.Kolam
import com.bspblueprint.naal.calendar.TamilCalendar
import com.bspblueprint.naal.scene.Scene
import com.bspblueprint.naal.scene.ScenePainter
import com.bspblueprint.naal.ui.Gold
import com.bspblueprint.naal.ui.css
import com.bspblueprint.naal.ui.daylight
import com.bspblueprint.naal.ui.lookOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

/**
 * A still picture of the street on the phone's lock screen, for those who switch it on. It changes when the street does,
 * at midnight and six times through the day. The home screen's own wallpaper is never touched.
 */
object LockPicture {
    enum class Result { DONE, LATER, REFUSED }

    private const val VERSION = 1
    /** How far down the screen the street begins and ends. The phone's clock goes above it, the fingerprint sensor below. */
    private const val TOP = .27f
    private const val END = .73f

    private val one = Mutex()
    private val hours = listOf(2, 6, 10, 14, 18, 22)

    /** The next time the picture on the lock screen is out of date: a new part of the day, or a new day. */
    fun nextChange(now: LocalDateTime): LocalDateTime =
        hours.map { now.toLocalDate().atTime(it, 0) }.firstOrNull { it > now } ?: now.toLocalDate().plusDays(1).atStartOfDay()

    // it outlives the home screen: someone who only glances at it still gets the new picture
    private val own = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** True while a picture is being made. */
    var working by mutableStateOf(false); private set

    /** Brings the lock screen up to date and paints the next picture ahead. */
    fun update(context: Context, store: Store) {
        val app = context.applicationContext
        own.launch {
            if (refresh(app, store) == Result.REFUSED) {
                store.lockPicture = false
                Toast.makeText(app, "This phone didn’t let Naal change the lock screen picture.", Toast.LENGTH_LONG).show()
                return@launch
            }
            delay(5000)
            prepare(app, store)
        }
    }

    /** Puts the picture up again, even if Naal believes it is there. */
    fun again(context: Context, store: Store) { store.lockShown = ""; update(context, store) }

    /** What the settings say about the picture: up to date, on its way, or taken down by the phone or another app. */
    enum class Status { UP, COMING, TAKEN }

    fun status(context: Context, store: Store): Status = when {
        store.lockShown != key(LocalDateTime.now(), store) -> Status.COMING
        WallpaperManager.getInstance(context).getWallpaperId(WallpaperManager.FLAG_LOCK) != store.lockId -> Status.TAKEN
        else -> Status.UP
    }

    private fun key(now: LocalDateTime, store: Store) = "$VERSION-${now.toLocalDate()}-${TamilCalendar.part(now.hour)}-${store.black}"

    /** The next street is painted while the home screen is open, so that in the background only the finished picture has to be put up. */
    private var painted = ""
    suspend fun prepare(context: Context, store: Store) {
        val at = nextChange(LocalDateTime.now())
        val part = TamilCalendar.part(at.hour)
        val key = "${at.toLocalDate()}-$part"
        if (store.lockPicture && painted != key && ScenePainter(context.applicationContext).get(at.toLocalDate(), part, scale(size(context))) != null) painted = key
    }

    /** The screen's width and height, held upright. */
    private fun size(context: Context): Pair<Int, Int> {
        val m = DisplayMetrics().also { @Suppress("DEPRECATION") context.applicationContext.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(it) }
        return min(m.widthPixels, m.heightPixels) to max(m.widthPixels, m.heightPixels)
    }

    private fun scale(size: Pair<Int, Int>) = max(size.second * (END - TOP) / 551f, size.first / 1000f).coerceIn(1f, 2.6f)

    /** Puts the picture for now on the lock screen, unless it is there already, and asks to be woken for the next one. */
    suspend fun refresh(context: Context, store: Store): Result = one.withLock {
        if (!store.lockPicture) return Result.LATER
        val app = context.applicationContext
        val now = LocalDateTime.now()
        plan(app, now)
        val part = TamilCalendar.part(now.hour)
        val key = key(now, store)
        if (store.lockShown == key) return Result.DONE
        val wallpapers = WallpaperManager.getInstance(app)
        if (!wallpapers.isWallpaperSupported || !wallpapers.isSetWallpaperAllowed) return Result.REFUSED
        val (w, h) = size(app)
        working = true
        try { put(app, store, wallpapers, now, part, key, w, h) } finally { working = false }
    }

    private suspend fun put(app: Context, store: Store, wallpapers: WallpaperManager, now: LocalDateTime, part: Int, key: String, w: Int, h: Int): Result {
        val scene = ScenePainter(app).get(now.toLocalDate(), part, scale(w to h))
        if (scene == null) { Log.w("Naal", "lock screen picture not painted in time: $key"); return Result.LATER }
        return withContext(Dispatchers.Default) {
            runCatching {
                val picture = draw(app, scene, store.black, w, h)
                val file = ByteArrayOutputStream().also { picture.compress(Bitmap.CompressFormat.JPEG, 94, it) }.toByteArray()
                picture.recycle()
                val id = wallpapers.setStream(ByteArrayInputStream(file), null, false, WallpaperManager.FLAG_LOCK)
                check(id != 0) { "Android took no picture" }
                store.lockId = id
                store.lockSetAt = System.currentTimeMillis()
                store.lockShown = key
                Log.d("Naal", "lock screen picture set: $key")
            }.fold({ Result.DONE }, { Log.w("Naal", "the lock screen picture was refused", it); Result.REFUSED })
        }
    }

    /** Takes Naal's picture off the lock screen, but leaves any other that was chosen since. */
    suspend fun remove(context: Context, store: Store) = one.withLock {
        val app = context.applicationContext
        app.getSystemService(AlarmManager::class.java).cancel(wake(app))
        val mine = store.lockShown.isNotEmpty()
        store.lockShown = ""
        if (mine) withContext(Dispatchers.IO) {
            val wallpapers = WallpaperManager.getInstance(app)
            runCatching { if (wallpapers.getWallpaperId(WallpaperManager.FLAG_LOCK) == store.lockId) wallpapers.clear(WallpaperManager.FLAG_LOCK) }
        }
    }

    private fun wake(app: Context) = PendingIntent.getBroadcast(app, 7, Intent(app, LockReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun plan(app: Context, now: LocalDateTime) {
        val at = nextChange(now).plusSeconds(5).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        app.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, wake(app))
    }

    private fun draw(app: Context, scene: Scene, black: Boolean, w: Int, h: Int): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val soft = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        val tamil = TamilCalendar.tamil(scene.date)
        val look = lookOf(tamil.month, black)
        val top = h * TOP
        val end = h * END
        val street = scene.image.asAndroidBitmap()

        // the sky goes on up to the top of the screen, a little darker there so that a white clock can be read
        val sky = Bitmap.createScaledBitmap(Bitmap.createBitmap(street, 0, 0, street.width, max(1, street.height / 40)), 1, 1, true).getPixel(0, 0)
        val high = if (black) Color.BLACK else ColorUtils.blendARGB(sky, Color.BLACK, .35f)
        c.drawRect(0f, 0f, w.toFloat(), top + 1, Paint().apply { shader = LinearGradient(0f, 0f, 0f, top, high, sky, Shader.TileMode.CLAMP) })

        // the same part of the street as on the home screen
        val unit = max((end - top) / street.height, w.toFloat() / street.width)
        val wide = w / unit
        val tall = (end - top) / unit
        val x = (street.width - wide) / 2 * 1.12f
        val y = (street.height - tall) / 2
        val band = RectF(0f, top, w.toFloat(), end)
        c.drawBitmap(street, Rect(x.toInt(), y.toInt(), (x + wide).toInt(), (y + tall).toInt()), band, soft)
        val blend = top + (end - top) * .16f
        c.drawRect(0f, top, w.toFloat(), blend, Paint().apply { shader = LinearGradient(0f, top, 0f, blend, sky, ColorUtils.setAlphaComponent(sky, 0), Shader.TileMode.CLAMP) })

        people(app, c, scene, w, end - (street.height - 524f / 551 * street.height - y) * unit, 285f / 551 * street.height * unit, soft)

        // below the street: the month's color, the day's kolam and the Tamil date
        c.drawRect(0f, end, w.toFloat(), h.toFloat(), Paint().apply { color = css(look.panel).toArgb() })
        c.save()
        c.clipRect(0f, end, w.toFloat(), h.toFloat())
        val k = w * .86f / 172
        c.translate(w / 2f - 80 * k, (end + h) / 2 - 80 * k)
        c.scale(k, k)
        c.drawPath(PathParser.createPathFromPathData(Kolam.path(scene.date)), Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f; color = ColorUtils.setAlphaComponent(Gold.toArgb(), 46) })
        c.restore()
        c.drawRect(0f, end - w * .004f, w.toFloat(), end + w * .004f, Paint().apply { color = Gold.toArgb() })

        fun line(text: String, size: Float, at: Float, ink: Int, font: Int) {
            if (text.isEmpty()) return
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = ResourcesCompat.getFont(app, font); textSize = w * size; color = ink; textAlign = Paint.Align.CENTER }
            val room = w * .88f
            if (p.measureText(text) > room) p.textSize *= room / p.measureText(text)
            c.drawText(text, w / 2f, h * at, p)
        }
        line("${TamilCalendar.monthName(tamil.month).ta} ${tamil.day} • ${TamilCalendar.weekday(scene.date)}", .074f, .776f, css(look.panelText).toArgb(), R.font.baloo_700)
        line(TamilCalendar.dayName(scene.date).name.ta, .046f, .808f, css(look.panelText).toArgb(), R.font.mukta_600)
        return out
    }

    /** The boy as he rests at this part of the day, with his lamp in the evening. */
    private fun people(app: Context, c: Canvas, scene: Scene, w: Int, feet: Float, size: Float, soft: Paint) {
        val light = daylight(scene.part, TamilCalendar.isWet(scene.date)).asAndroidColorFilter()
        val at = max(w * .27f, size * .33f)
        fun one(name: String, lit: Boolean) {
            val b = runCatching { app.assets.open("people/$name.webp").use { BitmapFactory.decodeStream(it) } }.getOrNull() ?: return
            val left = at - size / 2
            val up = feet - size * .921f
            c.drawBitmap(b, null, RectF(left, up, left + size, up + size), Paint(soft).apply { colorFilter = if (lit) null else light })
        }
        if (scene.part == 4) {
            one("lampon_00", true)
            val gx = at + .372f * size / 1.3f
            val gy = feet - .1f * size / 1.3f
            val r = .55f * size / 1.3f
            c.drawCircle(gx, gy, r, Paint().apply { shader = RadialGradient(gx, gy, r, intArrayOf(0x66FFB347, 0x22FF9A3C, 0), null, Shader.TileMode.CLAMP) })
        }
        one(listOf("sleep_00", "stand_00", "sit_00", "stand_00", "sit_00", "sleep_00")[scene.part], false)
    }
}

/** Wakes when the street changes, to change the lock screen's picture too. */
class LockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val work = goAsync()
        Log.d("Naal", "lock screen picture: woken for the next one")
        CoroutineScope(Dispatchers.Main).launch {
            try { withTimeoutOrNull(45_000) { LockPicture.refresh(context, Store.of(context)) } } finally { work.finish() }
        }
    }
}
