package io.github.amirmohammad.imagecropper.internal

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import io.github.amirmohammad.imagecropper.CropOptions
import io.github.amirmohammad.imagecropper.CropOutputFormat
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.refTo
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import platform.CoreGraphics.CGImageCreateWithImageInRect
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePNGRepresentation
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.posix.memcpy

internal actual fun createPlatformImageCodec(): ImageCodec = IosImageCodec

private object IosImageCodec : ImageCodec {
    override fun decode(bytes: ByteArray): ImageBitmap? = runCatching {
        val image = UIImage(bytes.toNSData())
        val encoded = UIImagePNGRepresentation(image.normalized())?.toByteArray()
            ?: return@runCatching null
        Image.makeFromEncoded(encoded).toComposeImageBitmap()
    }.getOrNull()

    @OptIn(ExperimentalForeignApi::class)
    override suspend fun crop(
        bytes: ByteArray,
        region: CropRegion,
        options: CropOptions,
    ): ByteArray = withContext(Dispatchers.Default) {
        val image = UIImage(bytes.toNSData()).normalized()
        val source = image.CGImage ?: throw IllegalArgumentException("Unsupported image")
        val cropRect = CGRectMake(
            x = region.left.toDouble(),
            y = region.top.toDouble(),
            width = region.width.toDouble(),
            height = region.height.toDouble(),
        )
        val croppedSource = CGImageCreateWithImageInRect(source, cropRect)
            ?: throw IllegalArgumentException("Invalid crop region")
        val croppedImage = UIImage.imageWithCGImage(croppedSource)
        val data = when (options.outputFormat) {
            CropOutputFormat.PNG -> UIImagePNGRepresentation(croppedImage)
            CropOutputFormat.JPEG -> UIImageJPEGRepresentation(
                croppedImage,
                options.quality / 100.0,
            )
        }
        data?.toByteArray() ?: throw IllegalStateException("Image encoding failed")
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun UIImage.normalized(): UIImage {
    val imageSize = size
    UIGraphicsBeginImageContextWithOptions(imageSize, false, scale)
    return try {
        imageSize.useContents {
            drawInRect(CGRectMake(0.0, 0.0, width, height))
        }
        UIGraphicsGetImageFromCurrentImageContext() ?: this
    } finally {
        UIGraphicsEndImageContext()
    }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toNSData(): NSData = usePinned { pinned ->
    NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    if (length == 0UL) return ByteArray(0)
    return ByteArray(length.toInt()).apply {
        memcpy(refTo(0), bytes, length)
    }
}
