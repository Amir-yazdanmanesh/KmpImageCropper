package io.github.amirmohammad.imagecropper.internal

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.amirmohammad.imagecropper.CropOptions
import io.github.amirmohammad.imagecropper.CropOutputFormat
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal actual fun createPlatformImageCodec(): ImageCodec = AndroidImageCodec

private object AndroidImageCodec : ImageCodec {
    override fun decode(bytes: ByteArray): ImageBitmap? =
        decodeOrientedBitmap(bytes)?.asImageBitmap()

    override suspend fun crop(
        bytes: ByteArray,
        region: CropRegion,
        options: CropOptions,
    ): ByteArray = withContext(Dispatchers.Default) {
        val source = decodeOrientedBitmap(bytes)
            ?: throw IllegalArgumentException("Unsupported image")
        val cropped = Bitmap.createBitmap(
            source,
            region.left,
            region.top,
            region.width,
            region.height,
        )

        try {
            ByteArrayOutputStream().use { output ->
                val format = when (options.outputFormat) {
                    CropOutputFormat.PNG -> Bitmap.CompressFormat.PNG
                    CropOutputFormat.JPEG -> Bitmap.CompressFormat.JPEG
                }
                check(cropped.compress(format, options.quality, output))
                output.toByteArray()
            }
        } finally {
            if (cropped !== source) cropped.recycle()
            source.recycle()
        }
    }

    private fun decodeOrientedBitmap(bytes: ByteArray): Bitmap? {
        val source = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val orientation = runCatching {
            ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix().apply {
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                    setRotate(180f)
                    postScale(-1f, 1f)
                }

                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    setRotate(90f)
                    postScale(-1f, 1f)
                }

                ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    setRotate(-90f)
                    postScale(-1f, 1f)
                }

                ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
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
