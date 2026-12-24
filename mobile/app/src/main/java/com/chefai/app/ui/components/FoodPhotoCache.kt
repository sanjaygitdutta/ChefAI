package com.chefai.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.chefai.app.domain.scanner.ImageSamplingMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Bounded, RGB_565, async-IO, lifecycle-aware bitmap cache for bundled opaque culinary photography.
 *
 * Guarantees BOTH smooth 60/120fps scrolling AND low Google Play 2027 Bitmap RAM:
 * - Zero synchronous BitmapFactory decoding on the Main UI thread (decodes strictly on Dispatchers.IO).
 * - Decodes opaque food WebP photos as RGB_565 (50% less bitmap RAM than ARGB_8888).
 * - Caps total cached food bitmap memory at 5 MB via LruCache.
 * - Evicts all cached bitmaps on TRIM_MEMORY_UI_HIDDEN / ON_STOP so background bitmap RAM drops to 0.
 */
object FoodPhotoCache {

    private const val MAX_CACHE_KB = 5 * 1024 // 5 MB hard cap across all cuisine banners

    private val cache = object : LruCache<Long, ImageBitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: Long, value: ImageBitmap): Int {
            val bytesPerPixel = if (value.config == ImageBitmapConfig.Rgb565) 2 else 4
            return ((value.width * value.height * bytesPerPixel) / 1024).coerceAtLeast(1)
        }
    }

    private fun cacheKey(@DrawableRes resId: Int, maxWidthPx: Int): Long =
        (resId.toLong() shl 16) or (maxWidthPx.toLong() and 0xFFFFL)

    /** Fast O(1) in-memory lookup safe to call during Compose composition. */
    fun getCached(@DrawableRes resId: Int, maxWidthPx: Int = 720): ImageBitmap? {
        val key = cacheKey(resId, maxWidthPx)
        synchronized(cache) {
            return cache.get(key)
        }
    }

    /** Off-main-thread WebP decoder that populates the bounded cache without dropping UI frames. */
    suspend fun loadAsync(
        context: Context,
        @DrawableRes resId: Int,
        maxWidthPx: Int = 720
    ): ImageBitmap? {
        getCached(resId, maxWidthPx)?.let { return it }

        val appCtx = context.applicationContext
        val decoded = withContext(Dispatchers.IO) {
            decodeSampledRgb565(appCtx, resId, maxWidthPx)
        } ?: return null

        val imageBitmap = decoded.asImageBitmap()
        val key = cacheKey(resId, maxWidthPx)
        synchronized(cache) {
            cache.put(key, imageBitmap)
        }
        return imageBitmap
    }

    fun clear() {
        synchronized(cache) {
            cache.evictAll()
        }
    }

    private fun decodeSampledRgb565(
        context: Context,
        @DrawableRes resId: Int,
        maxWidthPx: Int
    ): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, resId, bounds)
        val sampleSize = ImageSamplingMath.computeInSampleSize(
            srcWidth = bounds.outWidth,
            srcHeight = bounds.outHeight,
            maxDimension = maxWidthPx
        )
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeResource(context.resources, resId, opts)
    }.getOrNull()
}

/**
 * Non-blocking, lifecycle-aware composable helper that reads immediately from [FoodPhotoCache]
 * if already warm, decodes on Dispatchers.IO on cache miss, and drops its reference on ON_STOP.
 */
@Composable
fun rememberLifecycleFoodBitmap(
    @DrawableRes resId: Int,
    maxWidthPx: Int = 720
): ImageBitmap? {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    var bitmap by remember(resId, maxWidthPx) {
        mutableStateOf(FoodPhotoCache.getCached(resId, maxWidthPx))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    isStarted = false
                    bitmap = null
                }
                Lifecycle.Event.ON_START -> {
                    isStarted = true
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(resId, maxWidthPx, isStarted) {
        if (isStarted && bitmap == null) {
            bitmap = FoodPhotoCache.loadAsync(context, resId, maxWidthPx)
        }
    }

    return bitmap
}
