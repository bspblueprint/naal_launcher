package com.bspblueprint.naal.apps

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.bspblueprint.naal.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** An installed app. [key] stays the same across updates; [tamil] is its Tamil name, if there is a usual one. */
data class App(val key: String, val label: String, val tamil: String?, val component: ComponentName, val user: UserHandle)

/** The apps on the phone, with their own icons and names, kept up to date as apps come and go. */
class Apps(private val context: Context, private val scope: CoroutineScope, private val store: Store) {
    private val service = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val infos = ConcurrentHashMap<String, LauncherActivityInfo>()
    private val icons = ConcurrentHashMap<String, ImageBitmap>()
    private var job: Job? = null

    var all by mutableStateOf<List<App>>(emptyList()); private set
    /** Goes up when icons may have changed. */
    var version by mutableIntStateOf(0); private set

    private val watcher = object : LauncherApps.Callback() {
        override fun onPackageRemoved(p: String, u: UserHandle) = load()
        override fun onPackageAdded(p: String, u: UserHandle) = load()
        override fun onPackageChanged(p: String, u: UserHandle) = load()
        override fun onPackagesAvailable(p: Array<out String>, u: UserHandle, replacing: Boolean) = load()
        override fun onPackagesUnavailable(p: Array<out String>, u: UserHandle, replacing: Boolean) = load()
    }

    fun start() { service.registerCallback(watcher, Handler(Looper.getMainLooper())); load() }
    fun stop() = service.unregisterCallback(watcher)

    private fun load() {
        job?.cancel()
        job = scope.launch {
            val found = withContext(Dispatchers.Default) {
                val order = Collator.getInstance(Locale.ENGLISH)
                users.userProfiles.flatMap { u -> runCatching { service.getActivityList(null, u) }.getOrDefault(emptyList()) }
                    .filter { it.componentName.packageName != context.packageName }
                    .map { i ->
                        val key = i.componentName.flattenToShortString() + "#" + users.getSerialNumberForUser(i.user)
                        infos[key] = i
                        val label = i.label.toString()
                        App(key, label, TamilNames.of(label, i.componentName.packageName), i.componentName, i.user)
                    }
                    .sortedWith { a, b -> order.compare(a.label, b.label) }
            }
            icons.clear()
            all = found
            version++
            if (store.home == null && found.isNotEmpty()) store.home = withContext(Dispatchers.Default) { firstHome(found) }
        }
    }

    /** The app's own icon, exactly as the phone draws it. */
    suspend fun icon(app: App): ImageBitmap? = icons[app.key] ?: withContext(Dispatchers.IO) {
        runCatching {
            val px = (56 * context.resources.displayMetrics.density).toInt()
            infos[app.key]?.getBadgedIcon(context.resources.displayMetrics.densityDpi)?.toBitmap(px, px)?.asImageBitmap()
        }.getOrNull()?.also { icons[app.key] = it }
    }

    fun home(): List<App> { val by = all.associateBy { it.key }; return store.home.orEmpty().mapNotNull { by[it] } }

    fun pin(app: App): Boolean {
        val now = home().map { it.key }
        if (app.key in now) return true
        if (now.size >= Store.HOME_SLOTS) return false
        store.home = now + app.key
        return true
    }

    fun unpin(app: App) { store.home = store.home.orEmpty() - app.key }

    fun open(app: App, from: Rect?, options: Bundle?) = attempt { service.startMainActivity(app.component, app.user, from, options) }
    fun details(app: App) = attempt { service.startAppDetailsActivity(app.component, app.user, null, null) }
    fun uninstall(app: App) = attempt {
        context.startActivity(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.component.packageName, null)).putExtra(Intent.EXTRA_USER, app.user).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun attempt(block: () -> Unit) {
        try { block() } catch (e: ActivityNotFoundException) { sorry() } catch (e: SecurityException) { sorry() } catch (e: IllegalStateException) { sorry() }
    }

    private fun sorry() = Toast.makeText(context, "That app couldn’t be opened", Toast.LENGTH_SHORT).show()

    /** Phone, Messages, Camera, Photos, Maps, Music, Browser and Settings, whichever apps do those jobs on this phone. */
    private fun firstHome(apps: List<App>): List<String> {
        val pm = context.packageManager
        fun by(intent: Intent): App? {
            val a = runCatching { pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) }.getOrNull()?.activityInfo ?: return null
            return apps.find { it.component.packageName == a.packageName && it.component.className == a.name } ?: apps.find { it.component.packageName == a.packageName }
        }
        fun category(c: String) = by(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, c))
        fun called(vararg n: String) = apps.find { a -> n.any { a.label.equals(it, true) } }
        val picks = listOf(
            by(Intent(Intent.ACTION_DIAL)) ?: called("Phone", "Dialer"),
            by(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))) ?: called("Messages", "Messaging"),
            by(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) ?: called("Camera"),
            called("Photos", "Gallery") ?: category(Intent.CATEGORY_APP_GALLERY),
            category(Intent.CATEGORY_APP_MAPS) ?: called("Maps"),
            category(Intent.CATEGORY_APP_MUSIC) ?: called("Music", "YT Music", "YouTube Music"),
            category(Intent.CATEGORY_APP_BROWSER) ?: called("Chrome", "Browser"),
            by(Intent(android.provider.Settings.ACTION_SETTINGS)) ?: called("Settings"),
        ).filterNotNull().distinctBy { it.key }
        val more = listOf("WhatsApp", "YouTube", "Clock", "Calendar", "Contacts", "Files").mapNotNull { called(it) }
        return (picks + more + apps).distinctBy { it.key }.take(Store.HOME_SLOTS).map { it.key }
    }

}

/** The usual Tamil names of everyday apps. */
object TamilNames {
    private val byLabel = mapOf(
        "phone" to "அழைப்பு", "dialer" to "அழைப்பு", "messages" to "செய்திகள்", "messaging" to "செய்திகள்", "camera" to "படக்கருவி",
        "photos" to "படங்கள்", "gallery" to "படங்கள்", "maps" to "வரைபடம்", "music" to "இசை", "browser" to "உலாவி", "settings" to "அமைப்புகள்",
        "books" to "நூல்கள்", "calculator" to "கணிப்பான்", "calendar" to "நாட்காட்டி", "clock" to "கடிகாரம்", "contacts" to "தொடர்புகள்",
        "files" to "கோப்புகள்", "file manager" to "கோப்புகள்", "my files" to "கோப்புகள்", "email" to "மின்னஞ்சல்", "mail" to "மின்னஞ்சல்", "news" to "செய்தித்தாள்", "notes" to "குறிப்புகள்",
        "radio" to "வானொலி", "fm radio" to "வானொலி", "recorder" to "ஒலிப்பதிவு", "sound recorder" to "ஒலிப்பதிவு", "tasks" to "பணிகள்", "my tasks" to "பணிகள்", "torch" to "கைவிளக்கு", "videos" to "காணொளிகள்", "video" to "காணொளிகள்",
        "weather" to "வானிலை", "compass" to "திசைகாட்டி", "whatsapp" to "வாட்ஸ்அப்", "youtube" to "யூடியூப்", "chrome" to "குரோம்", "gmail" to "ஜிமெயில்",
        "google" to "கூகுள்", "facebook" to "ஃபேஸ்புக்", "instagram" to "இன்ஸ்டாகிராம்", "telegram" to "டெலிகிராம்",
    )

    fun of(label: String, pkg: String): String? = byLabel[label.trim().lowercase(Locale.ROOT)] ?: if (pkg == "com.android.settings") "அமைப்புகள்" else null
}
