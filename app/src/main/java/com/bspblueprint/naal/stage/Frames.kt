package com.bspblueprint.naal.stage

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/** A short run of pictures. Each is ready a little after it is asked for, the first one first. */
typealias Clip = List<Deferred<ImageBitmap?>>

/** The 3D people, drawn ahead of time as short runs of pictures: people/<clip>_<frame>.webp. Only a few clips are kept in memory. */
@OptIn(ExperimentalCoroutinesApi::class)
class Frames(private val assets: AssetManager) {
    private val counts: Map<String, Int> = (assets.list("people") ?: emptyArray())
        .filter { it.endsWith(".webp") }.groupingBy { it.substringBeforeLast('_') }.eachCount()
    private val kept = LinkedHashMap<String, Clip>(8, .75f, true)
    // two at a time, so reading ahead leaves the phone free to draw
    private val reader = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(2))

    /** Starts reading the clip and gives it back at once, so it can start playing with its first picture. */
    fun clip(name: String): Clip = kept.getOrPut(name) {
        List(counts[name] ?: 0) { i -> reader.async { load("people/%s_%02d.webp".format(name, i)) } }
    }.also {
        // about 1 MB a picture: keep at most 100 of them, and always the newest clip
        while (kept.size > 1 && kept.values.sumOf { c -> c.size } > 100) kept.remove(kept.keys.first())?.forEach { p -> p.cancel() }
    }

    suspend fun one(name: String): ImageBitmap? = clip(name).firstOrNull()?.await()

    /** Hardware pictures already sit where the screen is drawn from, so showing the next one costs almost nothing. */
    private fun load(path: String): ImageBitmap? = runCatching {
        assets.open(path).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.HARDWARE }) }
            ?: assets.open(path).use { BitmapFactory.decodeStream(it) }
    }.getOrNull()?.asImageBitmap()

    fun trim() { kept.values.forEach { c -> c.forEach { it.cancel() } }; kept.clear() }
}
