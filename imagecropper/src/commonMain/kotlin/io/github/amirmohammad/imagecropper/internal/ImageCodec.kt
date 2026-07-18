package io.github.amirmohammad.imagecropper.internal

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import io.github.amirmohammad.imagecropper.CropOptions

internal interface ImageCodec {
    fun decode(bytes: ByteArray, maxPreviewDimension: Int): DecodedImage?

    suspend fun crop(
        bytes: ByteArray,
        region: CropRegion,
        options: CropOptions,
    ): EncodedImage
}

internal class DecodedImage(
    val bitmap: ImageBitmap,
    val sourceSize: IntSize,
    private val releaseResource: () -> Unit = {},
) {
    private var isReleased: Boolean = false

    fun release() {
        if (isReleased) return
        isReleased = true
        releaseResource()
    }
}

internal data class EncodedImage(
    val bytes: ByteArray,
    val width: Int,
    val height: Int,
)

internal expect fun createPlatformImageCodec(): ImageCodec
