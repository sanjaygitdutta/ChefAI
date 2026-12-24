package com.chefai.app.domain.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import com.google.mlkit.vision.common.InputImage

/**
 * Pure-Kotlin sampling math kept cleanly testable on the JVM without Android dependencies.
 */
object ImageSamplingMath {
    /**
     * Computes a power-of-two BitmapFactory.inSampleSize so neither dimension exceeds [maxDimension].
     * Example: 8000x6000 (48 MP) with maxDimension=1280 -> inSampleSize=8 (1000x750, ~64x less RAM!).
     */
    fun computeInSampleSize(srcWidth: Int, srcHeight: Int, maxDimension: Int): Int {
        if (srcWidth <= 0 || srcHeight <= 0 || maxDimension <= 0) return 1
        var sample = 1
        var w = srcWidth
        var h = srcHeight
        while (w > maxDimension || h > maxDimension) {
            sample *= 2
            w /= 2
            h /= 2
        }
        return sample.coerceAtLeast(1)
    }
}

/**
 * Memory-safe Gallery image loader for ML Kit.
 *
 * Prevents 40–190 MB temporary bitmap memory spikes when users pick 12–50 MP camera photos
 * by decoding downsampled bitmaps capped at 1280px (ARGB_8888 as required by ML Kit) with
 * EXIF orientation preserved and returning an explicit cleanup callback to recycle immediately.
 */
object ImageMemoryHelper {

    data class DecodedScanInput(
        val inputImage: InputImage,
        val recycle: () -> Unit
    )

    fun loadDownsampledForMlKit(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1280
    ): DecodedScanInput? = runCatching {
        val resolver = context.contentResolver

        // 1. Read EXIF rotation without decoding pixels
        val rotationDegrees = resolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0

        // 2. Measure dimensions without allocating pixels
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

        val sampleSize = ImageSamplingMath.computeInSampleSize(
            srcWidth = bounds.outWidth,
            srcHeight = bounds.outHeight,
            maxDimension = maxDimension
        )

        // 3. Decode downsampled ARGB_8888 bitmap (~3–5 MB max instead of 48–190 MB)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@runCatching null

        DecodedScanInput(
            inputImage = InputImage.fromBitmap(bitmap, rotationDegrees),
            recycle = {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        )
    }.getOrNull()
}
