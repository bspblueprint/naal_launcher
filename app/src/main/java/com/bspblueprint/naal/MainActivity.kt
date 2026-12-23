package com.bspblueprint.naal

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bspblueprint.naal.apps.Apps
import com.bspblueprint.naal.apps.Widgets
import com.bspblueprint.naal.calendar.TamilCalendar
import com.bspblueprint.naal.lock.LockPicture
import com.bspblueprint.naal.notice.Bell
import com.bspblueprint.naal.saver.ChargeStart
import com.bspblueprint.naal.scene.ScenePainter
import com.bspblueprint.naal.stage.Frames
import com.bspblueprint.naal.stage.Stage
import com.bspblueprint.naal.talk.Act
import com.bspblueprint.naal.talk.Brain
import com.bspblueprint.naal.talk.Doer
import com.bspblueprint.naal.talk.Ear
import com.bspblueprint.naal.talk.Kurals
import com.bspblueprint.naal.talk.Stories
import com.bspblueprint.naal.talk.Line
import com.bspblueprint.naal.talk.TamilModel
import com.bspblueprint.naal.talk.Voice
import com.bspblueprint.naal.talk.Who
import com.bspblueprint.naal.ui.Home
import com.bspblueprint.naal.update.Updater
import com.bspblueprint.naal.ui.css
import com.bspblueprint.naal.ui.lookOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class MainActivity : ComponentActivity() {
    private val home = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val settings = MutableSharedFlow<Unit>(replay = 1)
    private lateinit var apps: Apps
    private lateinit var voice: Voice
    private lateinit var frames: Frames
    private lateinit var widgets: Widgets
    private lateinit var charge: ChargeStart
    private lateinit var stage: Stage

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        val store = Store.of(this)
        apps = Apps(this, lifecycleScope, store)
        apps.start()
        widgets = Widgets(this, store).also { it.tidy() }
        voice = Voice(this)
        val updater = Updater(this, lifecycleScope, store).also { Updater.current = it }
        frames = Frames(assets)
        val kurals by lazy { Kurals.load(this) }
        val stories by lazy { Stories.load(this) }
        val painter = ScenePainter(applicationContext)
        val doer = Doer(this, apps)
        val stage = Stage(lifecycleScope, store, frames, voice, Ear(this), Brain({ stories }, doer) { kurals })
        lifecycleScope.launch {
            // only while the home screen is in front, and only which app it was
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                Bell.rung.collect { pkg -> apps.all.firstOrNull { it.component.packageName == pkg }?.let { stage.notice(it.label, it.tamil) } }
            }
        }
        if (intent?.action == PREFERENCES) settings.tryEmit(Unit)
        this.stage = stage
        charge = ChargeStart(this, store) { stage.visible && stage.bubble == null }.also(lifecycle::addObserver)

        setContent {
            val state by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
            val resumed = state.isAtLeast(Lifecycle.State.RESUMED)
            LaunchedEffect(resumed) { if (resumed) updater.checkQuietly() }
            val now by produceState(LocalDateTime.now(), resumed) {
                while (resumed) { value = LocalDateTime.now(); delay(60_000 - System.currentTimeMillis() % 60_000 + 30) }
            }
            LaunchedEffect(resumed, now, store.lockPicture, store.black) {
                if (!resumed || !store.lockPicture) return@LaunchedEffect
                if (store.lockShown.isNotEmpty()) delay(1200) // the home screen comes first
                LockPicture.update(this@MainActivity, store)
            }
            // dark status bar icons over the light months, white ones over the dark
            val ink = css(lookOf(remember(now.toLocalDate()) { TamilCalendar.tamil(now.toLocalDate()).month }, store.black).ink)
            LaunchedEffect(ink) { WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = ink.red + ink.green + ink.blue < 1.5f }

            val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> stage.next = if (ok) Stage.Next.LISTEN else Stage.Next.CHOOSE }
            val calls = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { if (doer.mayRead) stage.next = Stage.Next.AGAIN }
            MaterialTheme(if (store.black) darkColorScheme() else lightColorScheme()) {
                Home(
                    store, apps, widgets, updater, stage, frames, painter, now, resumed, home, settings,
                    onSay = { word ->
                        lifecycleScope.launch { if (!voice.say(Who.AKKA, listOf(Line(word, true)))) Toast.makeText(this@MainActivity, "This phone has no Tamil voice yet. Add it in Settings, Phone’s voices.", Toast.LENGTH_LONG).show() }
                    },
                    onBoy = {
                        val allowed = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        // the phone's own question about the microphone comes up the first time he is tapped
                        if (stage.bubble != null || allowed || (store.micAsked && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO))) stage.tapped(allowed)
                        else { store.micAsked = true; mic.launch(Manifest.permission.RECORD_AUDIO) }
                    },
                    onAct = { a ->
                        if (a !is Act.LetCall) doer.does(a)
                        else if (store.callAsked && !shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS)) {
                            // Android no longer asks once it was refused twice, so its own page about Naal opens
                            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
                            true
                        } else { store.callAsked = true; stage.again = a.question; calls.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)); true }
                    },
                )
            }
        }
    }

    override fun onStart() { super.onStart(); widgets.start() }
    override fun onStop() { widgets.stop(); super.onStop() }

    @Deprecated("widgets are set up this way")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        widgets.answer(requestCode, resultCode == RESULT_OK)
    }

    override fun onResume() { super.onResume(); Updater.current?.resumed() }
    override fun onPause() { Updater.current?.paused(); super.onPause() }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean { charge.touched(); val r = super.dispatchTouchEvent(e); android.util.Log.d("Touch", "act ${e.actionMasked} ${e.x.toInt()},${e.y.toInt()} hist ${e.historySize} t ${e.eventTime} late ${android.os.SystemClock.uptimeMillis() - e.eventTime} -> $r"); return r }
    override fun onWindowFocusChanged(has: Boolean) { super.onWindowFocusChanged(has); android.util.Log.d("Touch", "focus $has") }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) home.tryEmit(Unit)
        if (intent.action == PREFERENCES) settings.tryEmit(Unit)
        if (BuildConfig.TRY) intent.getStringExtra("ask")?.let(stage::asked)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) frames.trim()
        if (level >= TRIM_MEMORY_BACKGROUND || level == TRIM_MEMORY_RUNNING_CRITICAL) TamilModel.drop()
    }

    override fun onDestroy() {
        Updater.current = null
        apps.stop()
        widgets.close()
        voice.close()
        super.onDestroy()
    }

    private companion object { const val PREFERENCES = "android.intent.action.APPLICATION_PREFERENCES" }
}
