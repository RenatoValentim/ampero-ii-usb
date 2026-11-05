package com.renatovalentim.amperousb.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.renatovalentim.amperousb.data.UserModels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pictures of each effect model (pedal, amp, cabinet, speaker, instrument), drawn for this app and
 * rendered by tools/thumbs into assets/thumbs/<code as 8 hex digits>.webp. User IRs share one picture.
 */
object ModelThumbs {
    const val DIR: String = "thumbs"
    const val USER_IR: String = "user_ir"

    /** Asset path of the picture for [code], or null when the model has none (Clone, NAM, FX loop…). */
    fun path(code: Int, available: Set<String>): String? {
        val name = if (UserModels.kindOf(code) == UserModels.Kind.IR) USER_IR else "%08x".format(code)
        return if ("$name.webp" in available) "$DIR/$name.webp" else null
    }

    @Volatile private var files: Set<String>? = null
    // ~200 px pictures are ~160 KB decoded; the largest category (~100 amps) needs ~16 MB to stay decoded.
    // Bounded by 1/8 of the heap so it never pressures the app.
    val CACHE_BYTES: Int = minOf(Runtime.getRuntime().maxMemory() / 8, 20L * 1024 * 1024).toInt()
    private val cache = object : LruCache<String, ImageBitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    fun available(context: Context): Set<String> =
        files ?: (context.assets.list(DIR)?.toSet() ?: emptySet()).also { files = it }

    /** True when [code] has a picture (cheap, safe on the main thread once the asset list is known). */
    fun has(context: Context, code: Int): Boolean = path(code, available(context)) != null

    /** Picture already decoded, without touching the disk (for the first frame). */
    fun cached(context: Context, code: Int): ImageBitmap? = path(code, available(context))?.let { cache.get(it) }

    /** Decodes a whole list ahead of time (e.g. a category of FX Select) so the grid never shows a blank. */
    fun preload(context: Context, codes: List<Int>) { codes.forEach { load(context, it) } }

    /** Decoded picture (cached); null when there is none or it cannot be read. Call off the main thread. */
    fun load(context: Context, code: Int): ImageBitmap? {
        val p = path(code, available(context)) ?: return null
        cache.get(p)?.let { return it }
        return try {
            context.assets.open(p).use { BitmapFactory.decodeStream(it) }?.asImageBitmap()?.also { cache.put(p, it) }
        } catch (e: Exception) { null }
    }
}

/**
 * Picture of an effect model. A model that has a picture never shows anything else while it loads (no
 * flash of the old tile: regression), and an already decoded one is there from the first frame;
 * [fallback] is only for models without a picture (Clone, NAM, FX loop…).
 */
@Composable
fun ModelThumb(code: Int, modifier: Modifier, alpha: Float = 1f, fallback: @Composable () -> Unit = {}) {
    val ctx = LocalContext.current.applicationContext // never hold the Activity in the cache path
    if (!ModelThumbs.has(ctx, code)) { fallback(); return }
    // state keyed by the code: when the selected block changes, the old picture must not stay
    // (regression: the old state kept the previous model's picture, so a new block showed the old one)
    val state = remember(code) { mutableStateOf(ModelThumbs.cached(ctx, code)) }
    LaunchedEffect(code) {
        if (state.value == null) state.value = withContext(Dispatchers.IO) { ModelThumbs.load(ctx, code) }
    }
    val bmp = state.value
    if (bmp != null) Image(bmp, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit, alpha = alpha)
    else androidx.compose.foundation.layout.Box(modifier) // same size, empty until decoded
}

/**
 * What a model shows wherever a picture goes (FX Select grid, selected block): its rendered picture, or for
 * modules drawn only as icons (Clone, NAM) the module icon on a dark tile. Nothing else is ever shown first
 * (regression: an old coloured tile flashed before the picture, and Clone/NAM/FX blocks showed nothing).
 */
@Composable
fun ModelPicture(code: Int, module: String, modifier: Modifier, alpha: Float = 1f) {
    ModelThumb(code, modifier, alpha) { ModuleIconTile(module, modifier, alpha) }
}

/** Modules that have no rendered picture and use their line icon instead. */
val ICON_TILE_MODULES: Set<String> = setOf("CLONE", "NAM")

@Composable
fun ModuleIconTile(module: String, modifier: Modifier, alpha: Float = 1f) {
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp)).background(Color(0xFF151518).copy(alpha = alpha))
            .border(1.dp, Color(0xFF2E2E33).copy(alpha = alpha), androidx.compose.foundation.shape.RoundedCornerShape(6.dp)),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        ModuleIcon(module, moduleColor(module).copy(alpha = alpha), Modifier.size(maxWidth * 0.62f))
    }
}
