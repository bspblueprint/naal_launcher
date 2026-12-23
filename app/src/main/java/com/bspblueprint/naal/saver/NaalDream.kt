package com.bspblueprint.naal.saver

import android.service.dreams.DreamService
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.bspblueprint.naal.Store
import com.bspblueprint.naal.scene.ScenePainter
import com.bspblueprint.naal.stage.Frames
import com.bspblueprint.naal.talk.Ear
import com.bspblueprint.naal.talk.Voice

/** Android's own screen saver, which the phone starts while it charges or stands in a dock. Any touch ends it. */
class NaalDream : DreamService(), LifecycleOwner, SavedStateRegistryOwner {
    private val life = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    private var voice: Voice? = null
    private var frames: Frames? = null
    override val lifecycle: Lifecycle get() = life
    override val savedStateRegistry get() = saved.savedStateRegistry

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        if (life.currentState == Lifecycle.State.INITIALIZED) { saved.performRestore(null); life.currentState = Lifecycle.State.CREATED }
        val v = Voice(this).also { voice = it }
        val f = Frames(assets).also { frames = it }
        val view = ComposeView(this)
        window.decorView.let { it.setViewTreeLifecycleOwner(this); it.setViewTreeSavedStateRegistryOwner(this) }
        view.setContent { Saver(Store.of(this), f, ScenePainter(applicationContext), v, Ear(this)) }
        setContentView(view)
    }

    override fun onDreamingStarted() { super.onDreamingStarted(); life.currentState = Lifecycle.State.RESUMED }
    override fun onDreamingStopped() { life.currentState = Lifecycle.State.CREATED; super.onDreamingStopped() }

    override fun onDetachedFromWindow() {
        life.currentState = Lifecycle.State.DESTROYED
        voice?.close(); frames?.trim()
        super.onDetachedFromWindow()
    }
}
