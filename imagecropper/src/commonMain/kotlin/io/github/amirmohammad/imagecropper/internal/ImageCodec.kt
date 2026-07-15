package io.github.amirmohammad.imagecropper.internal

import androidx.compose.ui.graphics.ImageBitmap
import io.github.amirmohammad.imagecropper.CropOptions

internal interface ImageCodec {
    fun decode(bytes: ByteArray): ImageBitmap?

    suspend fun crop(
        bytes: ByteArray,
        region: CropRegion,
        options: CropOptions,
    ): ByteArray
}

internal expect fun createPlatformImageCodec(): ImageCodec
