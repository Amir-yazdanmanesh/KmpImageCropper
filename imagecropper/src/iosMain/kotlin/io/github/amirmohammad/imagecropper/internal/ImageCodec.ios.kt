package io.github.amirmohammad.imagecropper.internal

import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.IntSize
import io.github.amirmohammad.imagecropper.CropOptions
import io.github.amirmohammad.imagecropper.CropOutputFormat
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.coroutines.coroutineContext
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.cValuesOf
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.refTo
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryGetValue
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFNumberCreate
import platform.CoreFoundation.CFNumberGetValue
import platform.CoreFoundation.CFNumberRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.kCFAllocatorDefault
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFNumberIntType
import platform.CoreGraphics.CGImageCreateWithImageInRect
import platform.CoreGraphics.CGImageGetHeight
import platform.CoreGraphics.CGImageGetWidth
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGImageRef
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.ImageIO.CGImageSourceCopyPropertiesAtIndex
import platform.ImageIO.CGImageSourceCreateThumbnailAtIndex
import platform.ImageIO.CGImageSourceCreateWithData
import platform.ImageIO.CGImageSourceRef
import platform.ImageIO.kCGImageSourceCreateThumbnailFromImageAlways
import platform.ImageIO.kCGImageSourceCreateThumbnailWithTransform
import platform.ImageIO.kCGImageSourceThumbnailMaxPixelSize
import platform.ImageIO.kCGImagePropertyOrientation
import platform.ImageIO.kCGImagePropertyPixelHeight
import platform.ImageIO.kCGImagePropertyPixelWidth
import platform.UIKit.UIImage
import platform.UIKit.UIImagePNGRepresentation
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.posix.memcpy

internal actual fun createPlatformImageCodec(): ImageCodec = IosImageCodec

private object IosImageCodec : ImageCodec {
    @OptIn(ExperimentalForeignApi::class)
    override fun decode(bytes: ByteArray, maxPreviewDimension: Int): DecodedImage? =
        withImageSource(bytes) { source ->
            val info = source.imageInfo() ?: return@withImageSource null
            val thumbnail = source.createOrientedThumbnail(maxPreviewDimension)
                ?: return@withImageSource null
            try {
                val encoded = UIImagePNGRepresentation(UIImage.imageWithCGImage(thumbnail))
                    ?.toByteArray()
                    ?: return@withImageSource null
                DecodedImage(
                    bitmap = Image.makeFromEncoded(encoded).toComposeImageBitmap(),
                    sourceSize = info.orientedSize,
                )
            } finally {
                CGImageRelease(thumbnail)
            }
        }

    @OptIn(ExperimentalForeignApi::class)
    override suspend fun crop(
        bytes: ByteArray,
        region: CropRegion,
        options: CropOptions,
    ): EncodedImage = withContext(Dispatchers.Default) {
        coroutineContext.ensureActive()
        withImageSource(bytes) { source ->
            val info = source.imageInfo()
                ?: throw IllegalArgumentException("Unsupported image")
            val sourceSize = info.orientedSize

            val targetSize = computeOutputSize(region, options.maxOutputSize)
            val requiredScale = minOf(
                targetSize.width.toDouble() / region.width,
                targetSize.height.toDouble() / region.height,
            )
            val desiredProcessingDimension = ceil(
                max(sourceSize.width, sourceSize.height) * requiredScale,
            ).toInt().coerceAtLeast(1)
            val processingLimit = options.maxOutputSize?.let { maximum ->
                max(MAX_PROCESSING_DIMENSION, max(maximum.width, maximum.height))
            } ?: Int.MAX_VALUE
            val processingDimension = desiredProcessingDimension.coerceAtMost(processingLimit)
            val thumbnail = source.createOrientedThumbnail(processingDimension)
                ?: throw IllegalArgumentException("Unsupported image")

            try {
                coroutineContext.ensureActive()
                val thumbnailSize = thumbnail.pixelSize()
                val scaleX = thumbnailSize.width.toDouble() / sourceSize.width
                val scaleY = thumbnailSize.height.toDouble() / sourceSize.height
                val left = floor(region.left * scaleX).toInt()
                    .coerceIn(0, thumbnailSize.width - 1)
                val top = floor(region.top * scaleY).toInt()
                    .coerceIn(0, thumbnailSize.height - 1)
                val right = ceil((region.left + region.width) * scaleX).toInt()
                    .coerceIn(left + 1, thumbnailSize.width)
                val bottom = ceil((region.top + region.height) * scaleY).toInt()
                    .coerceIn(top + 1, thumbnailSize.height)
                val croppedSource = CGImageCreateWithImageInRect(
                    thumbnail,
                    CGRectMake(
                        x = left.toDouble(),
                        y = top.toDouble(),
                        width = (right - left).toDouble(),
                        height = (bottom - top).toDouble(),
                    ),
                ) ?: throw IllegalArgumentException("Invalid crop region")

                try {
                    val croppedImage = UIImage.imageWithCGImage(croppedSource)
                    EncodedImage(
                        bytes = croppedImage.encode(targetSize, options),
                        width = targetSize.width,
                        height = targetSize.height,
                    )
                } finally {
                    CGImageRelease(croppedSource)
                }
            } finally {
                CGImageRelease(thumbnail)
            }
        } ?: throw IllegalArgumentException("Unsupported image")
    }
}

@OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)
private fun UIImage.encode(targetSize: IntSize, options: CropOptions): ByteArray {
    val outputBounds = CGRectMake(
        x = 0.0,
        y = 0.0,
        width = targetSize.width.toDouble(),
        height = targetSize.height.toDouble(),
    )
    val format = UIGraphicsImageRendererFormat().apply {
        scale = 1.0
        opaque = options.outputFormat == CropOutputFormat.JPEG
    }
    val renderer = UIGraphicsImageRenderer(
        size = CGSizeMake(targetSize.width.toDouble(), targetSize.height.toDouble()),
        format = format,
    )
    val data = when (options.outputFormat) {
        CropOutputFormat.PNG -> renderer.PNGDataWithActions { drawInRect(outputBounds) }
        CropOutputFormat.JPEG -> renderer.JPEGDataWithCompressionQuality(
            compressionQuality = options.quality / 100.0,
        ) {
            drawInRect(outputBounds)
        }
    }
    return data.toByteArray()
}

@OptIn(ExperimentalForeignApi::class)
private inline fun <T> withImageSource(
    bytes: ByteArray,
    block: (CGImageSourceRef) -> T?,
): T? = bytes.usePinned { pinned ->
    if (bytes.isEmpty()) return@usePinned null
    val data = CFDataCreate(
        allocator = kCFAllocatorDefault,
        bytes = pinned.addressOf(0).reinterpret(),
        length = bytes.size.toLong(),
    ) ?: return@usePinned null
    try {
        val source = CGImageSourceCreateWithData(data, null) ?: return@usePinned null
        try {
            block(source)
        } finally {
            CFRelease(source.reinterpret())
        }
    } finally {
        CFRelease(data.reinterpret())
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun CGImageSourceRef.imageInfo(): SourceImageInfo? {
    val properties = CGImageSourceCopyPropertiesAtIndex(this, 0uL, null) ?: return null
    return try {
        val width = properties.intValue(kCGImagePropertyPixelWidth) ?: return null
        val height = properties.intValue(kCGImagePropertyPixelHeight) ?: return null
        if (width <= 0 || height <= 0) return null
        val orientation = when (properties.intValue(kCGImagePropertyOrientation) ?: 1) {
            2 -> ImageOrientation.FLIP_HORIZONTAL
            3 -> ImageOrientation.ROTATE_180
            4 -> ImageOrientation.FLIP_VERTICAL
            5 -> ImageOrientation.TRANSPOSE
            6 -> ImageOrientation.ROTATE_90
            7 -> ImageOrientation.TRANSVERSE
            8 -> ImageOrientation.ROTATE_270
            else -> ImageOrientation.NORMAL
        }
        SourceImageInfo(rawSize = IntSize(width, height), orientation = orientation)
    } finally {
        CFRelease(properties.reinterpret())
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun CFDictionaryRef.intValue(key: CFStringRef?): Int? = memScoped {
    val number: CFNumberRef = CFDictionaryGetValue(this@intValue, key)?.reinterpret()
        ?: return@memScoped null
    val value = alloc<IntVar>()
    if (CFNumberGetValue(number, kCFNumberIntType, value.ptr)) value.ptr[0] else null
}

@OptIn(ExperimentalForeignApi::class)
private fun CGImageSourceRef.createOrientedThumbnail(maximumDimension: Int): CGImageRef? =
    memScoped {
        val options = CFDictionaryCreateMutable(kCFAllocatorDefault, 0, null, null)
            ?: return@memScoped null
        val maximumNumber = CFNumberCreate(
            kCFAllocatorDefault,
            kCFNumberIntType,
            cValuesOf(maximumDimension),
        ) ?: run {
            CFRelease(options.reinterpret())
            return@memScoped null
        }
        try {
            CFDictionarySetValue(
                options,
                kCGImageSourceCreateThumbnailFromImageAlways,
                kCFBooleanTrue,
            )
            CFDictionarySetValue(
                options,
                kCGImageSourceCreateThumbnailWithTransform,
                kCFBooleanTrue,
            )
            CFDictionarySetValue(
                options,
                kCGImageSourceThumbnailMaxPixelSize,
                maximumNumber,
            )
            CGImageSourceCreateThumbnailAtIndex(this@createOrientedThumbnail, 0uL, options)
        } finally {
            CFRelease(maximumNumber.reinterpret())
            CFRelease(options.reinterpret())
        }
    }

@OptIn(ExperimentalForeignApi::class)
private fun CGImageRef.pixelSize(): IntSize = IntSize(
    width = CGImageGetWidth(this).toInt(),
    height = CGImageGetHeight(this).toInt(),
)

@OptIn(ExperimentalForeignApi::class)
private fun platform.Foundation.NSData.toByteArray(): ByteArray {
    if (length == 0UL) return ByteArray(0)
    return ByteArray(length.toInt()).apply {
        memcpy(refTo(0), bytes, length)
    }
}

private const val MAX_PROCESSING_DIMENSION = 4096
