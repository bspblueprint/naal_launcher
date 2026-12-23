package com.bspblueprint.naal.saver

import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.bspblueprint.naal.Store
import com.bspblueprint.naal.scene.ScenePainter
import com.bspblueprint.naal.stage.Frames
import com.bspblueprint.naal.talk.Ear
import com.bspblueprint.naal.talk.Voice
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The same screen saver, shown from Naal's settings or when the charger is plugged in. It keeps the screen on until it is touched.
 * When the charger started it, it also goes when the charger does, and after half an hour the phone may turn its screen off as usual.
 */
class SaverActivity : ComponentActivity() {
    private lateinit var voice: Voice

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        if (intent.getBooleanExtra(CHARGING, false)) lifecycleScope.launch {
            val end = SystemClock.elapsedRealtime() + HALF_HOUR
            var without = 0
            while (true) {
                delay(2000)
                // a fast charger lets go for a moment while it starts, so look three times
                without = if (charging()) 0 else without + 1
                if (without == 3) { finish(); break }
                if (SystemClock.elapsedRealtime() > end) window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        voice = Voice(this)
        val frames = Frames(assets)
        setContent { Saver(Store.of(this), frames, ScenePainter(applicationContext), voice, Ear(this)) }
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean { if (e.actionMasked == MotionEvent.ACTION_UP) { if (intent.getBooleanExtra(CHARGING, false)) closedAt = SystemClock.elapsedRealtime(); finish() }; return true }
    override fun onStop() { super.onStop(); finish() }
    override fun onDestroy() { voice.close(); super.onDestroy() }

    companion object {
        const val CHARGING = "charging"
        private const val HALF_HOUR = 30 * 60_000L
        /** When a touch last closed the one that the charger opened, on the phone's running clock. */
        var closedAt = Long.MIN_VALUE / 2; private set
    }
}
