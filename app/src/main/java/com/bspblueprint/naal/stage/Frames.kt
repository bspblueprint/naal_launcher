package com.bspblueprint.naal.stage

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/** The 3D people, drawn ahead of time as short runs of pictures: people/<clip>_<frame>.webp. Only a few clips are kept in memory. */
class Frames(private val assets: AssetManager) {
    private val counts: Map<String, Int> = (assets.list("people") ?: emptyArray())
        .filter { it.endsWith(".webp") }.groupingBy { it.substringBeforeLast('_') }.eachCount()
    private val kept = LinkedHashMap<String, List<ImageBitmap>>(8, .75f, true)

    fun count(clip: String) = counts[clip] ?: 0

    suspend fun get(clip: String): List<ImageBitmap> {
        kept[clip]?.let { return it }
        val frames = withContext(Dispatchers.Default) {
            coroutineScope { (0 until count(clip)).map { i -> async { load("people/%s_%02d.webp".format(clip, i)) } }.awaitAll().filterNotNull() }
        }
        kept[clip] = frames
        // about 1 MB a frame: keep at most 45 of them
        while (kept.size > 1 && kept.values.sumOf { it.size } > 45) kept.remove(kept.keys.first())
        return frames
    }

    private fun load(path: String): ImageBitmap? = runCatching { assets.open(path).use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()

    fun trim() = kept.clear()
}
