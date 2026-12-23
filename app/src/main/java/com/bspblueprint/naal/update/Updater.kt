package com.bspblueprint.naal.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bspblueprint.naal.BuildConfig
import com.bspblueprint.naal.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** A version that can be downloaded. [number] is its build number, the last part of its name. */
data class Release(val number: Int, val name: String, val url: String, val size: Long, val sha256: String?)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Newest : UpdateState
    data class Found(val release: Release) : UpdateState
    data class Getting(val release: Release, val percent: Int) : UpdateState
    data class Preparing(val release: Release) : UpdateState
    /** Downloaded, and waiting for the person's answer to Android's question. */
    data class Asking(val release: Release) : UpdateState
    data class Problem(val message: String, val release: Release? = null) : UpdateState
}

/**
 * Finds a newer Naal among this project's public releases on GitHub, downloads it, and hands it to Android, which asks before it installs.
 * This is the only thing Naal uses the internet for, and it sends nothing about the phone or its owner.
 */
class Updater(private val context: Context, private val scope: CoroutineScope, private val store: Store) {
    var state by mutableStateOf<UpdateState>(UpdateState.Idle); private set
    private var job: Job? = null

    /** An update that Naal found by itself comes first in the settings. One that was asked for there stays where it was asked for. */
    var first = false

    private var front = false

    init {
        // files up to this version are done with; a newer one that was downloaded and never installed can still be
        val files = context.cacheDir.listFiles().orEmpty().filter { it.name.endsWith(".apk") || it.name.endsWith(".part") }.associateWith { number(it.name) }
        val newest = files.filterValues { it != null && it > BuildConfig.VERSION_CODE }.maxByOrNull { it.value!! }
        asked?.takeIf { alive(it.id) }?.let { state = UpdateState.Asking(it.release) } ?: run {
            asked = null
            newest?.let { (f, n) -> state = UpdateState.Asking(release(f.name.removePrefix("Naal-").removeSuffix(".apk"), n!!, f.length())) }
        }
        val installer = context.packageManager.packageInstaller
        val left = runCatching { installer.mySessions.map { it.sessionId } }.getOrDefault(emptyList()).filter { it != asked?.id }
        scope.launch(Dispatchers.IO) {
            for (f in files.keys) if (f != newest?.key) f.delete()
            for (id in left) runCatching { installer.abandonSession(id) }
        }
    }

    /** At most once a day, and silent when there is nothing new or no internet. */
    fun checkQuietly() {
        val now = System.currentTimeMillis()
        if (!store.updateCheck || job?.isActive == true || now - store.updateCheckedAt in 0..DAY) return
        job = scope.launch { runCatching { newest() }.onSuccess { r ->
            store.updateCheckedAt = now
            if (r.number > BuildConfig.VERSION_CODE && r.number > ((state as? UpdateState.Asking)?.release?.number ?: 0)) { state = UpdateState.Found(r); first = true }
        } }
    }

    fun check() = start {
        first = false
        state = UpdateState.Checking
        val r = newest()
        store.updateCheckedAt = System.currentTimeMillis()
        state = if (r.number <= BuildConfig.VERSION_CODE) UpdateState.Newest else if (ready(r) != null) UpdateState.Asking(r) else UpdateState.Found(r)
    }

    /** Forgets what was downloaded and looks again. */
    fun startOver() {
        job?.cancel()
        forget()
        context.cacheDir.listFiles()?.forEach { if (number(it.name) != null) it.delete() }
        check()
    }

    fun allowed() = context.packageManager.canRequestPackageInstalls()
    fun allowIntent() = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    /** Downloads it if that is still to be done, and has Android ask. If Android's question is already waiting, it is shown again. */
    fun install(r: Release) {
        asked?.let { if (it.release.number == r.number && it.question != null && alive(it.id)) { show(it); return } }
        start(r) {
            val file = ready(r) ?: run {
                state = UpdateState.Getting(r, 0)
                withContext(Dispatchers.IO) { download(r) { p -> scope.launch { if (state is UpdateState.Getting) state = UpdateState.Getting(r, p) } } }
            }
            state = UpdateState.Preparing(r)
            withContext(Dispatchers.IO) { inspect(file) }?.let { file.delete(); state = UpdateState.Problem(it, r); return@start }
            forget()
            val id = withContext(Dispatchers.IO) { hand(file) }
            asked = Asked(id, r)
            withContext(Dispatchers.IO) { commit(id) }
            // Android answers with its question within seconds; if that gets lost, the button starts again from the downloaded file
            delay(20_000)
            if (state is UpdateState.Preparing) state = UpdateState.Asking(r)
        }
    }

    /** Naal came to the front. A question that couldn't be shown until now is shown, once: closing it must not bring it back at every turn. */
    fun resumed() {
        front = true
        asked?.let { if (it.question != null && !it.shown) show(it) }
    }

    fun paused() {
        front = false
        asked?.let { if (it.showing) it.shown = true }
    }

    /** Android is ready to ask. Only an app in front may open a screen, so with the screen off or another app open it waits for [resumed]. */
    private fun question(id: Int, question: Intent) {
        val a = asked?.takeIf { it.id == id } ?: return
        a.question = question
        state = UpdateState.Asking(a.release)
        Log.d("Naal", "Android wants to ask about the update, and Naal is ${if (front) "in front" else "not in front"}")
        if (front) show(a)
    }

    private fun show(a: Asked) {
        a.showing = true
        state = UpdateState.Asking(a.release)
        // opened over Naal and not as a task of its own, where an old question could come back in place of this one
        runCatching { context.startActivity(Intent(a.question).apply { flags = flags and Intent.FLAG_ACTIVITY_NEW_TASK.inv() }) }
            .onFailure { Log.w("Naal", "the install question didn't open", it); state = UpdateState.Problem("Android’s install question didn’t open. Try again, or install it from the download page.", a.release); forget() }
    }

    private fun alive(id: Int) = runCatching { context.packageManager.packageInstaller.getSessionInfo(id) != null }.getOrDefault(false)

    private fun forget() {
        val a = asked ?: return
        asked = null
        runCatching { context.packageManager.packageInstaller.abandonSession(a.id) }
    }

    private fun file(r: Release) = File(context.cacheDir, "Naal-${r.name}.apk")
    private fun ready(r: Release) = file(r).takeIf { it.exists() && (r.size <= 0 || it.length() == r.size) }

    private fun start(r: Release? = null, block: suspend () -> Unit) {
        job?.cancel()
        job = scope.launch {
            try { block() } catch (e: NoRoom) { state = UpdateState.Problem("Naal couldn’t prepare the update. Free some storage and try again.", r) } catch (e: IOException) { Log.w("Naal", "no answer from GitHub", e); state = UpdateState.Problem("Couldn’t reach GitHub. Check the internet and try again.", r) } catch (e: org.json.JSONException) { state = UpdateState.Problem("GitHub’s answer couldn’t be read. Try again later.", r) }
            catch (e: SecurityException) { Log.w("Naal", "the installer refused", e); state = UpdateState.Problem("Android couldn’t start the install. Try again, or install it from the download page.", r) }
        }
    }

    private fun result(id: Int, ok: Boolean, message: String) {
        val r = asked?.takeIf { it.id == id }?.release ?: return // an older try
        asked = null
        state = if (ok) UpdateState.Newest else UpdateState.Problem(message, r)
    }

    private suspend fun newest(): Release = withContext(Dispatchers.IO) {
        val c = open("https://api.github.com/repos/${BuildConfig.REPO}/releases/latest")
        c.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            when (c.responseCode) {
                200 -> parse(c.inputStream.bufferedReader().readText())
                403, 429 -> fromPage() // phones on one mobile network share an address, and GitHub counts them together
                else -> throw IOException("GitHub answered ${c.responseCode}")
            }
        } finally { c.disconnect() }
    }

    /** The newest version by where the project's "latest release" page leads. It isn't limited, but tells neither size nor checksum. */
    private fun fromPage(): Release {
        val c = open("https://github.com/${BuildConfig.REPO}/releases/latest")
        c.instanceFollowRedirects = false
        try { return parsePage(c.getHeaderField("Location") ?: throw IOException("GitHub answered ${c.responseCode}")) } finally { c.disconnect() }
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000; readTimeout = 20_000
        setRequestProperty("User-Agent", "Naal-launcher")
    }

    private suspend fun download(r: Release, progress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val file = File(context.cacheDir, "Naal-${r.name}.part")
        val c = open(r.url)
        try {
            if (c.responseCode != 200) throw IOException("GitHub answered ${c.responseCode}")
            val size = if (r.size > 0) r.size else c.contentLengthLong
            val hash = MessageDigest.getInstance("SHA-256")
            var done = 0L
            var shown = 0
            file.outputStream().use { out ->
                c.inputStream.use { input ->
                    val part = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive()
                        val n = input.read(part)
                        if (n < 0) break
                        out.write(part, 0, n); hash.update(part, 0, n); done += n
                        val p = (done * 100 / size.coerceAtLeast(1)).toInt().coerceAtMost(100)
                        if (p != shown) { shown = p; progress(p) }
                    }
                }
            }
            if ((size > 0 && done != size) || (r.sha256 != null && hash.digest().joinToString("") { "%02x".format(it) } != r.sha256)) { file.delete(); throw IOException("incomplete download") }
            file(r).also { if (!file.renameTo(it)) throw IOException("the download couldn't be kept") }
        } finally { c.disconnect() }
    }

    /** Null if Android will accept the file as an update of this app, or why not. */
    private fun inspect(file: File): String? {
        val pm = context.packageManager
        val flag = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val new = pm.getPackageArchiveInfo(file.path, flag)
        if (new == null || new.packageName != context.packageName) return "The downloaded file isn’t a Naal app. Try again."
        // some phones don't read the signer of a file; Android checks it again when it installs
        val theirs = signers(new)
        if (theirs.isNotEmpty() && theirs != signers(pm.getPackageInfo(context.packageName, flag)))
            return "This version was signed with a different key, so Android can’t install it over this one. Uninstall Naal once, then install the new version from GitHub. That resets Naal’s settings."
        return null
    }

    private fun signers(p: PackageInfo): Set<String> =
        ((if (Build.VERSION.SDK_INT >= 28) p.signingInfo?.apkContentsSigners else @Suppress("DEPRECATION") p.signatures) ?: emptyArray()).map { it.toCharsString() }.toSet()

    /** Copies the file into a new install session. The file itself stays until the new version runs, so that trying again needs no download. */
    private fun hand(file: File): Int {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(context.packageName); setSize(file.length()) }
        var id = -1
        try {
            id = installer.createSession(params)
            installer.openSession(id).use { s -> s.openWrite("naal", 0, file.length()).use { out -> file.inputStream().use { it.copyTo(out, 1 shl 16) }; s.fsync(out) } }
        } catch (e: IOException) { if (id >= 0) runCatching { installer.abandonSession(id) }; Log.w("Naal", "no room to install", e); throw NoRoom() }
        return id
    }

    private fun commit(id: Int) = context.packageManager.packageInstaller.openSession(id).use { s ->
        val back = PendingIntent.getBroadcast(context, id, Intent(context, UpdateReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
        s.commit(back.intentSender)
    }

    private class NoRoom : IOException()

    /** An install session that Android was given, and its question once that has come. */
    private class Asked(val id: Int, val release: Release) {
        var question: Intent? = null
        var showing = false
        var shown = false
    }

    companion object {
        private const val DAY = 24 * 60 * 60 * 1000L
        /** The open launcher's updater, for the installer's answer. */
        @Volatile var current: Updater? = null

        /** Kept while the app runs, also when its screen is made anew. */
        private var asked: Asked? = null

        /** Android's answer about install session [id]. */
        fun answer(id: Int, question: Intent?, ok: Boolean, message: String) {
            val u = current
            if (u == null) asked?.takeIf { it.id == id }?.let { if (question != null) it.question = question else asked = null }
            else if (question != null) u.question(id, question) else u.result(id, ok, message)
        }

        /** The build number in a downloaded file's name, like Naal-1.0.56.apk or the same with .part; null for other files. */
        fun number(file: String): Int? = Regex("Naal-\\d+\\.\\d+\\.(\\d+)\\.(apk|part)").matchEntire(file)?.groupValues?.get(1)?.toIntOrNull()

        private fun release(name: String, number: Int, size: Long) = Release(number, name, "https://github.com/${BuildConfig.REPO}/releases/download/v$name/Naal-$name.apk", size, null)

        /** From an address like https://github.com/owner/project/releases/tag/v1.0.40, whose file is always named the same way. */
        fun parsePage(location: String): Release {
            val tag = Regex("/releases/tag/(v\\d+\\.\\d+\\.\\d+)$").find(location)?.groupValues?.get(1) ?: throw IOException("no version in the address")
            val name = tag.removePrefix("v")
            return release(name, name.substringAfterLast('.').toInt(), 0)
        }

        fun parse(json: String): Release {
            val o = JSONObject(json)
            val tag = o.getString("tag_name")
            val files = o.getJSONArray("assets")
            val apk = (0 until files.length()).map { files.getJSONObject(it) }.firstOrNull { it.getString("name").endsWith(".apk") } ?: throw IOException("no APK in $tag")
            val number = tag.substringAfterLast('.').toIntOrNull() ?: throw IOException("unknown version $tag")
            return Release(number, tag.removePrefix("v"), apk.getString("browser_download_url"), apk.getLong("size"), apk.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"))
        }
    }
}

/** Android's answers while it installs. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        fun no(message: String) = Updater.answer(id, null, false, message)
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        Log.d("Naal", "the installer says $status about $id")
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION") val ask = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (ask != null) Updater.answer(id, ask, false, "") else no("Android couldn’t ask about the install. Try again.")
            }
            PackageInstaller.STATUS_SUCCESS -> Updater.answer(id, null, true, "")
            PackageInstaller.STATUS_FAILURE_ABORTED -> no("Not installed. You can try again any time.")
            PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> no("Android can’t install it over this version. Uninstall Naal once, then install the new version from GitHub.")
            else -> no("Android couldn’t install it: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "no reason given"}")
        }
    }
}
