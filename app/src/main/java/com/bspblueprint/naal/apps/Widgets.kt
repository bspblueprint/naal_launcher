package com.bspblueprint.naal.apps

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.bspblueprint.naal.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import kotlin.math.ceil

/** The widgets that one app offers. */
class Offer(val app: String, val packageName: String, val widgets: List<AppWidgetProviderInfo>)

/**
 * The widgets of other apps on Naal's pages. Android keeps a number for each of them, and asks the person once whether Naal may show them.
 * Where they stand is in [Desk].
 */
class Widgets(private val activity: Activity, private val store: Store) {
    private val manager = AppWidgetManager.getInstance(activity)
    private val host = AppWidgetHost(activity.applicationContext, HOST)
    private val views = HashMap<Int, AppWidgetHostView>()

    /** One that was picked and isn't on a page yet. */
    private class New(val id: Int, val info: AppWidgetProviderInfo, val tile: Tile, val page: Int, val cells: Int)
    private var new: New? = null

    /** Told the page that a new widget came to stand on, or null if it couldn't be added. */
    var placed: (Int?) -> Unit = {}

    /** Numbers that were given out for a widget that never came to a page are given back. */
    fun tidy() {
        val kept = store.desk.tiles.map { it.id }.toSet()
        runCatching { host.appWidgetIds.filter { it !in kept && it != new?.id }.forEach { host.deleteAppWidgetId(it) } }
    }

    fun start() { runCatching { host.startListening() }.onFailure { Log.w("Naal", "widgets don't get news", it) } }
    fun stop() { runCatching { host.stopListening() } }
    fun close() { views.clear() }

    fun info(id: Int): AppWidgetProviderInfo? = runCatching { manager.getAppWidgetInfo(id) }.getOrNull()
    fun name(info: AppWidgetProviderInfo): String = info.loadLabel(activity.packageManager).orEmpty()

    /** The widget itself, taken out of where it was shown before. Null if its app is gone. */
    fun view(id: Int): View? {
        val info = info(id) ?: return null
        val v = views[id] ?: runCatching { host.createView(activity, id, info) }.getOrNull()?.also { views[id] = it } ?: return null
        (v.parent as? ViewGroup)?.removeView(v)
        return v
    }

    /** Lets the widget lay itself out for its size, in dp. */
    fun sized(id: Int, w: Int, h: Int) { views[id]?.let { v -> runCatching { @Suppress("DEPRECATION") v.updateAppWidgetSize(Bundle(), w, h, w, h) } } }

    /** How it looks now, to carry around. */
    fun picture(id: Int): ImageBitmap? = views[id]?.takeIf { it.width > 0 && it.height > 0 }?.let { v ->
        runCatching { Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }.asImageBitmap() }.getOrNull()
    }

    /** True if there is a list under this spot of the screen that moves up and down by itself. */
    fun scrolls(x: Float, y: Float): Boolean = views.values.any { it.isShown && scrolls(it, x.toInt(), y.toInt()) }

    private fun scrolls(v: View, x: Int, y: Int): Boolean {
        if (v.visibility != View.VISIBLE) return false
        val at = IntArray(2).also { v.getLocationInWindow(it) }
        if (x !in at[0] until at[0] + v.width || y !in at[1] until at[1] + v.height) return false
        return v.canScrollVertically(1) || v.canScrollVertically(-1) || (v is ViewGroup && (0 until v.childCount).any { scrolls(v.getChildAt(it), x, y) })
    }

    /** Everything that can be added, by app. */
    suspend fun offers(): List<Offer> = withContext(Dispatchers.IO) {
        val pm = activity.packageManager
        val order = Collator.getInstance()
        val all = runCatching { activity.getSystemService(LauncherApps::class.java).profiles.flatMap { manager.getInstalledProvidersForProfile(it) } }.getOrDefault(emptyList())
        all.filter { it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 && (Build.VERSION.SDK_INT < 28 || it.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER == 0) }
            .groupBy { it.provider.packageName }.map { (p, list) ->
                Offer(runCatching { pm.getApplicationInfo(p, 0).loadLabel(pm).toString() }.getOrDefault(p), p, list.sortedWith { a, b -> order.compare(name(a), name(b)) })
            }.sortedWith { a, b -> order.compare(a.app, b.app) }
    }

    /** The picture its app gives of it, or the app's icon. */
    suspend fun preview(info: AppWidgetProviderInfo): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val d = info.loadPreviewImage(activity, 0) ?: info.loadIcon(activity, activity.resources.displayMetrics.densityDpi) ?: return@runCatching null
            val k = minOf(1f, 480f / maxOf(d.intrinsicWidth, d.intrinsicHeight, 1))
            val w = (d.intrinsicWidth * k).toInt().coerceAtLeast(1)
            val h = (d.intrinsicHeight * k).toInt().coerceAtLeast(1)
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { d.setBounds(0, 0, w, h); d.draw(Canvas(it)) }.asImageBitmap()
        }.getOrNull()
    }

    /** How many spots it asks for when a spot is this large, in pixels. */
    fun span(info: AppWidgetProviderInfo, cellW: Float, cellH: Float, rows: Int): Pair<Int, Int> {
        val edge = 8 * activity.resources.displayMetrics.density
        return ceil((info.minWidth + edge) / cellW).toInt().coerceIn(1, 4) to ceil((info.minHeight + edge) / cellH).toInt().coerceIn(1, rows)
    }

    /** Adds it to this page, or a later one with room. Android may first ask whether Naal may, and the widget's app what it should show. */
    fun add(info: AppWidgetProviderInfo, w: Int, h: Int, page: Int, cells: Int) {
        val id = runCatching { host.allocateAppWidgetId() }.getOrElse { placed(null); return }
        new = New(id, info, Tile(id, w, h), page, cells)
        if (runCatching { manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null) }.getOrDefault(false)) { setUp(); return }
        val ask = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider).putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
        @Suppress("DEPRECATION") runCatching { activity.startActivityForResult(ask, BIND) }.onFailure { drop() }
    }

    private fun setUp() {
        val n = new ?: return
        val optional = Build.VERSION.SDK_INT >= 28 && n.info.widgetFeatures and OPTIONAL == OPTIONAL
        if (n.info.configure == null || optional) { finish(); return }
        runCatching { host.startAppWidgetConfigureActivityForResult(activity, n.id, 0, SET_UP, null) }.onFailure { Log.w("Naal", "a widget couldn't be set up", it); drop() }
    }

    private fun finish() {
        val n = new ?: return
        new = null
        store.desk = store.desk.room(n.tile, n.page, n.cells)
        placed((store.desk.find(n.tile.key) as? Place.Cell)?.page)
    }

    private fun drop() { new?.let { runCatching { host.deleteAppWidgetId(it.id) } }; new = null; placed(null) }

    /** An answer to one of the questions above; false if it was about something else. */
    fun answer(request: Int, ok: Boolean): Boolean {
        if (request != BIND && request != SET_UP) return false
        if (!ok) { new?.let { runCatching { host.deleteAppWidgetId(it.id) } }; new = null } else if (request == BIND) setUp() else finish()
        return true
    }

    fun remove(tile: Tile) {
        store.desk = store.desk.without(tile.key)
        views.remove(tile.id)
        runCatching { host.deleteAppWidgetId(tile.id) }
    }

    private companion object {
        const val HOST = 1
        const val BIND = 71
        const val SET_UP = 72
        /** Works without being set up, and can be set up later. */
        const val OPTIONAL = 4 or 1
    }
}
