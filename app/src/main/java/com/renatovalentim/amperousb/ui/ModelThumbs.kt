package com.renatovalentim.amperousb.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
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
    // ~200 px pictures are ~160 KB decoded; 6 MB keeps a whole category on screen without re-decoding
    private val cache = object : LruCache<String, ImageBitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    fun available(context: Context): Set<String> =
        files ?: (context.assets.list(DIR)?.toSet() ?: emptySet()).also { files = it }

    /** Decoded picture (cached); null when there is none or it cannot be read. Call off the main thread. */
    fun load(context: Context, code: Int): ImageBitmap? {
        val p = path(code, available(context)) ?: return null
        cache.get(p)?.let { return it }
        return try {
            context.assets.open(p).use { BitmapFactory.decodeStream(it) }?.asImageBitmap()?.also { cache.put(p, it) }
        } catch (e: Exception) { null }
    }
}

/** Picture of an effect model, or [fallback] while loading / when it has none. */
@Composable
fun ModelThumb(code: Int, modifier: Modifier, alpha: Float = 1f, fallback: @Composable () -> Unit = {}) {
    val ctx = LocalContext.current.applicationContext // never hold the Activity in the cache path
    val img by produceState<ImageBitmap?>(null, code) { value = withContext(Dispatchers.IO) { ModelThumbs.load(ctx, code) } }
    val bmp = img
    if (bmp != null) Image(bmp, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit, alpha = alpha)
    else fallback()
}
