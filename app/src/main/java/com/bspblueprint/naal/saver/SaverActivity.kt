package com.bspblueprint.naal.saver

import android.os.Bundle
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.bspblueprint.naal.Store
import com.bspblueprint.naal.scene.ScenePainter
import com.bspblueprint.naal.stage.Frames
import com.bspblueprint.naal.talk.Ear
import com.bspblueprint.naal.talk.Voice

/** The same screen saver, shown from Naal's settings. It keeps the screen on until it is touched. */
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
        voice = Voice(this)
        val frames = Frames(assets)
        setContent { Saver(Store.of(this), frames, ScenePainter(applicationContext), voice, Ear(this)) }
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean { if (e.actionMasked == MotionEvent.ACTION_UP) finish(); return true }
    override fun onStop() { super.onStop(); finish() }
    override fun onDestroy() { voice.close(); super.onDestroy() }
}
