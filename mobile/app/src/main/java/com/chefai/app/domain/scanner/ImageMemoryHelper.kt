package com.chefai.app.domain.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import java.io.ByteArrayOutputStream

/**
 * Pure-Kotlin sampling & rotation math kept cleanly testable on the JVM.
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

    /**
     * Normalizes any sensor/EXIF angle to one of ML Kit's strictly accepted {0, 90, 180, 270} degrees.
     */
    fun normalizeMlKitRotation(degrees: Int): Int {
        val mod = ((degrees % 360) + 360) % 360
        return when {
            mod in 45..134 -> 90
            mod in 135..224 -> 180
            mod in 225..314 -> 270
            else -> 0
        }
    }

    data class CropBounds(val left: Int, val top: Int, val width: Int, val height: Int)

    /**
     * Computes a safe centered framing-box crop rectangle so distracting table/mat borders are
     * trimmed before sending a live camera capture to Vision AI.
     */
    fun computeCenterCropBounds(
        srcWidth: Int,
        srcHeight: Int,
        widthFraction: Float = 0.84f,
        heightFraction: Float = 0.78f
    ): CropBounds {
        if (srcWidth <= 0 || srcHeight <= 0) return CropBounds(0, 0, 0, 0)
        val w = (srcWidth * widthFraction.coerceIn(0.3f, 1f)).toInt().coerceIn(1, srcWidth)
        val h = (srcHeight * heightFraction.coerceIn(0.3f, 1f)).toInt().coerceIn(1, srcHeight)
        val left = ((srcWidth - w) / 2).coerceIn(0, srcWidth - w)
        val top = ((srcHeight - h) / 2).coerceIn(0, srcHeight - h)
        return CropBounds(left = left, top = top, width = w, height = h)
    }
}

/**
 * Memory-safe, OEM-compatible image decoder for both CameraX ImageCapture (JPEG/YUV)
 * and Android Gallery URIs.
 *
 * Returns a downsampled ARGB_8888 Bitmap (<= 1280px) plus normalized ML Kit rotation so
 * callers can construct independent [InputImage.fromBitmap] instances for parallel ML Kit
 * engines (OCR + Food AI / Produce AI) with zero shared ByteBuffer corruption or
 * ImageFormat.JPEG IllegalArgumentExceptions.
 */
object ImageMemoryHelper {

    data class DecodedScanBitmap(
        val bitmap: Bitmap,
        val rotationDegrees: Int
    ) {
        fun createInputImage(): InputImage = InputImage.fromBitmap(bitmap, rotationDegrees)

        fun recycle() {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    /**
     * Extracts raw bytes from a CameraX [ImageProxy] quickly so [ImageProxy.close] can be called
     * immediately without stalling the camera pipeline, then decodes a downsampled ARGB_8888 Bitmap.
     */
    data class CapturedFrameBytes(
        val jpegBytes: ByteArray?,
        val fallbackBitmap: Bitmap?,
        val rotationDegrees: Int
    )

    fun extractFrameFromProxy(proxy: ImageProxy): CapturedFrameBytes {
        val rotation = ImageSamplingMath.normalizeMlKitRotation(proxy.imageInfo.rotationDegrees)
        return try {
            if (proxy.format == ImageFormat.JPEG && proxy.planes.isNotEmpty()) {
                val buffer = proxy.planes[0].buffer
                buffer.rewind()
                val bytes = ByteArray(buffer.remaining())
                buffer.get(bytes)
                CapturedFrameBytes(jpegBytes = bytes, fallbackBitmap = null, rotationDegrees = rotation)
            } else {
                // CameraX 1.4 built-in YUV/RGB -> ARGB_8888 conversion fallback
                val bmp = runCatching { proxy.toBitmap() }.getOrNull()
                CapturedFrameBytes(jpegBytes = null, fallbackBitmap = bmp, rotationDegrees = rotation)
            }
        } finally {
            runCatching { proxy.close() }
        }
    }

    /**
     * Decodes [CapturedFrameBytes] off the main thread into a <= [maxDimension]px ARGB_8888 Bitmap.
     */
    fun decodeCapturedFrame(
        frame: CapturedFrameBytes,
        maxDimension: Int = 1280
    ): DecodedScanBitmap? = runCatching {
        val bytes = frame.jpegBytes
        if (bytes != null && bytes.isNotEmpty()) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val sample = ImageSamplingMath.computeInSampleSize(
                srcWidth = bounds.outWidth,
                srcHeight = bounds.outHeight,
                maxDimension = maxDimension
            )
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@runCatching null
            return@runCatching DecodedScanBitmap(decoded, frame.rotationDegrees)
        }

        val fallback = frame.fallbackBitmap ?: return@runCatching null
        val maxSide = maxOf(fallback.width, fallback.height)
        if (maxSide > maxDimension && maxSide > 0) {
            val ratio = maxDimension.toFloat() / maxSide.toFloat()
            val newW = (fallback.width * ratio).toInt().coerceAtLeast(1)
            val newH = (fallback.height * ratio).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(fallback, newW, newH, true)
            if (scaled != fallback && !fallback.isRecycled) fallback.recycle()
            DecodedScanBitmap(scaled, frame.rotationDegrees)
        } else {
            DecodedScanBitmap(fallback, frame.rotationDegrees)
        }
    }.getOrNull()

    fun loadDownsampledForMlKit(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1280
    ): DecodedScanBitmap? = runCatching {
        val resolver = context.contentResolver

        val rotationDegrees = resolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0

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

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@runCatching null

        DecodedScanBitmap(
            bitmap = bitmap,
            rotationDegrees = ImageSamplingMath.normalizeMlKitRotation(rotationDegrees)
        )
    }.getOrNull()

    /**
     * Prepares a compact upright JPEG (<= 768px, ~45-85 KB) for QuantumRho's Gemini 3.1 Flash-Lite proxy.
     * Optionally crops to the camera center framing box, recycles all intermediate bitmaps immediately,
     * and leaves [decoded] intact (caller still owns recycling [decoded]).
     */
    fun encodeForVisionAi(
        decoded: DecodedScanBitmap,
        cropToCenterBox: Boolean,
        maxDimension: Int = 768,
        jpegQuality: Int = 82
    ): ByteArray? = runCatching {
        val src = decoded.bitmap
        if (src.isRecycled || src.width <= 0 || src.height <= 0) return@runCatching null

        var upright: Bitmap = src
        var ownedUpright = false
        if (decoded.rotationDegrees != 0) {
            val matrix = Matrix().apply { postRotate(decoded.rotationDegrees.toFloat()) }
            upright = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
            ownedUpright = upright !== src
        }

        var cropped: Bitmap = upright
        var ownedCropped = false
        try {
            if (cropToCenterBox) {
                val rect = ImageSamplingMath.computeCenterCropBounds(upright.width, upright.height)
                if (rect.width > 0 && rect.height > 0 &&
                    (rect.width < upright.width || rect.height < upright.height)
                ) {
                    cropped = Bitmap.createBitmap(upright, rect.left, rect.top, rect.width, rect.height)
                    ownedCropped = cropped !== upright
                }
            }

            var finalBmp: Bitmap = cropped
            var ownedFinal = false
            try {
                val maxSide = maxOf(cropped.width, cropped.height)
                if (maxSide > maxDimension && maxSide > 0) {
                    val scale = maxDimension.toFloat() / maxSide.toFloat()
                    val newW = (cropped.width * scale).toInt().coerceAtLeast(1)
                    val newH = (cropped.height * scale).toInt().coerceAtLeast(1)
                    finalBmp = Bitmap.createScaledBitmap(cropped, newW, newH, true)
                    ownedFinal = finalBmp !== cropped
                }

                val out = ByteArrayOutputStream(64 * 1024)
                val ok = finalBmp.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(50, 95), out)
                if (ok) out.toByteArray() else null
            } finally {
                if (ownedFinal && !finalBmp.isRecycled) finalBmp.recycle()
            }
        } finally {
            if (ownedCropped && !cropped.isRecycled) cropped.recycle()
            if (ownedUpright && !upright.isRecycled) upright.recycle()
        }
    }.getOrNull()
}
