package io.github.amirmohammad.imagecropper.internal

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Matrix
import android.graphics.Rect
import android.media.ExifInterface
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import io.github.amirmohammad.imagecropper.CropOptions
import io.github.amirmohammad.imagecropper.CropOutputFormat
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal actual fun createPlatformImageCodec(): ImageCodec = AndroidImageCodec

private object AndroidImageCodec : ImageCodec {
    override fun decode(bytes: ByteArray, maxPreviewDimension: Int): DecodedImage? {
        val info = inspectImage(bytes) ?: return null
        val sampleSize = calculatePreviewSampleSize(info.orientedSize, maxPreviewDimension)
        val source = BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sampleSize },
        ) ?: return null
        val oriented = orientBitmap(source, info.orientation)
        val preview = scaleToMaximumDimension(oriented, maxPreviewDimension)
        return DecodedImage(
            bitmap = preview.asImageBitmap(),
            sourceSize = info.orientedSize,
            releaseResource = { preview.recycle() },
        )
    }

    override suspend fun crop(
        bytes: ByteArray,
        region: CropRegion,
        options: CropOptions,
    ): EncodedImage = withContext(Dispatchers.Default) {
        val info = inspectImage(bytes) ?: throw IllegalArgumentException("Unsupported image")
        val rawRegion = mapOrientedRegionToRaw(region, info).clampTo(info.rawSize)
        val targetSize = computeOutputSize(region, options.maxOutputSize)
        val sampleSize = calculateCropSampleSize(region, targetSize)
        coroutineContext.ensureActive()

        @Suppress("DEPRECATION")
        val decoder = BitmapRegionDecoder.newInstance(bytes, 0, bytes.size, false)
        val decoded = try {
            decoder.decodeRegion(
                Rect(
                    rawRegion.left,
                    rawRegion.top,
                    rawRegion.left + rawRegion.width,
                    rawRegion.top + rawRegion.height,
                ),
                BitmapFactory.Options().apply { inSampleSize = sampleSize },
            ) ?: throw IllegalArgumentException("Invalid crop region")
        } finally {
            @Suppress("DEPRECATION")
            decoder.recycle()
        }

        coroutineContext.ensureActive()
        val oriented = orientBitmap(decoded, info.orientation)
        try {
            val outputBitmap = scaleToSize(oriented, targetSize)
            try {
                val outputBytes = ByteArrayOutputStream().use { output ->
                    val format = when (options.outputFormat) {
                        CropOutputFormat.PNG -> Bitmap.CompressFormat.PNG
                        CropOutputFormat.JPEG -> Bitmap.CompressFormat.JPEG
                    }
                    check(outputBitmap.compress(format, options.quality, output))
                    output.toByteArray()
                }
                EncodedImage(
                    bytes = outputBytes,
                    width = outputBitmap.width,
                    height = outputBitmap.height,
                )
            } finally {
                if (outputBitmap !== oriented) outputBitmap.recycle()
            }
        } finally {
            oriented.recycle()
        }
    }

    private fun inspectImage(bytes: ByteArray): SourceImageInfo? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val orientation = runCatching {
            ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL).toImageOrientation()
        return SourceImageInfo(
            rawSize = IntSize(bounds.outWidth, bounds.outHeight),
            orientation = orientation,
        )
    }

    private fun orientBitmap(source: Bitmap, orientation: ImageOrientation): Bitmap {
        val matrix = Matrix().apply {
            when (orientation) {
                ImageOrientation.NORMAL -> Unit
                ImageOrientation.FLIP_HORIZONTAL -> setScale(-1f, 1f)
                ImageOrientation.ROTATE_180 -> setRotate(180f)
                ImageOrientation.FLIP_VERTICAL -> {
                    setRotate(180f)
                    postScale(-1f, 1f)
                }

                ImageOrientation.TRANSPOSE -> {
                    setRotate(90f)
                    postScale(-1f, 1f)
                }

                ImageOrientation.ROTATE_90 -> setRotate(90f)
                ImageOrientation.TRANSVERSE -> {
                    setRotate(-90f)
                    postScale(-1f, 1f)
                }

                ImageOrientation.ROTATE_270 -> setRotate(-90f)
            }
        }
        if (matrix.isIdentity) return source

        return try {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
                .also { oriented ->
                    if (oriented !== source) source.recycle()
                }
        } catch (error: Exception) {
            source.recycle()
            throw error
        }
    }
}

private fun Int.toImageOrientation(): ImageOrientation = when (this) {
    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> ImageOrientation.FLIP_HORIZONTAL
    ExifInterface.ORIENTATION_ROTATE_180 -> ImageOrientation.ROTATE_180
    ExifInterface.ORIENTATION_FLIP_VERTICAL -> ImageOrientation.FLIP_VERTICAL
    ExifInterface.ORIENTATION_TRANSPOSE -> ImageOrientation.TRANSPOSE
    ExifInterface.ORIENTATION_ROTATE_90 -> ImageOrientation.ROTATE_90
    ExifInterface.ORIENTATION_TRANSVERSE -> ImageOrientation.TRANSVERSE
    ExifInterface.ORIENTATION_ROTATE_270 -> ImageOrientation.ROTATE_270
    else -> ImageOrientation.NORMAL
}

private fun calculatePreviewSampleSize(size: IntSize, maximumDimension: Int): Int {
    var sampleSize = 1
    val longestSide = max(size.width, size.height)
    while (longestSide / sampleSize > maximumDimension && sampleSize <= Int.MAX_VALUE / 2) {
        sampleSize *= 2
    }
    return sampleSize
}

private fun calculateCropSampleSize(region: CropRegion, target: IntSize): Int {
    var sampleSize = 1
    while (region.width / (sampleSize * 2) >= target.width &&
        region.height / (sampleSize * 2) >= target.height &&
        sampleSize <= Int.MAX_VALUE / 2
    ) {
        sampleSize *= 2
    }
    return sampleSize
}

private fun scaleToMaximumDimension(source: Bitmap, maximumDimension: Int): Bitmap {
    val longestSide = max(source.width, source.height)
    if (longestSide <= maximumDimension) return source
    val scale = maximumDimension.toFloat() / longestSide
    val target = IntSize(
        width = (source.width * scale).roundToInt().coerceAtLeast(1),
        height = (source.height * scale).roundToInt().coerceAtLeast(1),
    )
    return scaleToSize(source, target).also { scaled ->
        if (scaled !== source) source.recycle()
    }
}

private fun scaleToSize(source: Bitmap, target: IntSize): Bitmap {
    if (source.width == target.width && source.height == target.height) return source
    return Bitmap.createScaledBitmap(source, target.width, target.height, true)
}

private fun CropRegion.clampTo(size: IntSize): CropRegion {
    val left = left.coerceIn(0, size.width - 1)
    val top = top.coerceIn(0, size.height - 1)
    val right = (this.left + width).coerceIn(left + 1, size.width)
    val bottom = (this.top + height).coerceIn(top + 1, size.height)
    return CropRegion(left, top, right - left, bottom - top)
}
