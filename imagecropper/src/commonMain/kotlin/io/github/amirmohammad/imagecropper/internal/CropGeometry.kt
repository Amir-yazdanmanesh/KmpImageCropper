package io.github.amirmohammad.imagecropper.internal

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import io.github.amirmohammad.imagecropper.CropSize
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

internal data class CropRegion(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

internal fun computeDisplayedImageRect(containerSize: IntSize, imageSize: IntSize): Rect {
    if (containerSize.width <= 0 ||
        containerSize.height <= 0 ||
        imageSize.width <= 0 ||
        imageSize.height <= 0
    ) {
        return Rect.Zero
    }

    val scale = min(
        containerSize.width.toFloat() / imageSize.width,
        containerSize.height.toFloat() / imageSize.height,
    )
    val drawWidth = imageSize.width * scale
    val drawHeight = imageSize.height * scale
    val left = (containerSize.width - drawWidth) / 2f
    val top = (containerSize.height - drawHeight) / 2f
    return Rect(left, top, left + drawWidth, top + drawHeight)
}

internal fun computeDefaultCropRect(displayedImageRect: Rect, aspectRatio: Float?): Rect {
    if (displayedImageRect.width <= 0f || displayedImageRect.height <= 0f) return Rect.Zero

    var width = displayedImageRect.width * DEFAULT_CROP_FRACTION
    var height = displayedImageRect.height * DEFAULT_CROP_FRACTION
    if (aspectRatio != null && aspectRatio.isFinite() && aspectRatio > 0f) {
        if (width / height > aspectRatio) {
            width = height * aspectRatio
        } else {
            height = width / aspectRatio
        }
    }

    val center = displayedImageRect.center
    return Rect(
        left = center.x - width / 2f,
        top = center.y - height / 2f,
        right = center.x + width / 2f,
        bottom = center.y + height / 2f,
    )
}

internal fun mapCropRectToSourcePixels(
    cropRect: Rect,
    displayedImageRect: Rect,
    sourceSize: IntSize,
): CropRegion? {
    if (displayedImageRect.width <= 0f ||
        displayedImageRect.height <= 0f ||
        sourceSize.width <= 0 ||
        sourceSize.height <= 0
    ) {
        return null
    }

    val left = cropRect.left.coerceIn(displayedImageRect.left, displayedImageRect.right)
    val top = cropRect.top.coerceIn(displayedImageRect.top, displayedImageRect.bottom)
    val right = cropRect.right.coerceIn(left, displayedImageRect.right)
    val bottom = cropRect.bottom.coerceIn(top, displayedImageRect.bottom)
    val scaleX = sourceSize.width / displayedImageRect.width
    val scaleY = sourceSize.height / displayedImageRect.height

    val sourceLeft = floor((left - displayedImageRect.left) * scaleX)
        .toInt()
        .coerceIn(0, sourceSize.width - 1)
    val sourceTop = floor((top - displayedImageRect.top) * scaleY)
        .toInt()
        .coerceIn(0, sourceSize.height - 1)
    val sourceRight = ceil((right - displayedImageRect.left) * scaleX)
        .toInt()
        .coerceIn(sourceLeft + 1, sourceSize.width)
    val sourceBottom = ceil((bottom - displayedImageRect.top) * scaleY)
        .toInt()
        .coerceIn(sourceTop + 1, sourceSize.height)

    return CropRegion(
        left = sourceLeft,
        top = sourceTop,
        width = sourceRight - sourceLeft,
        height = sourceBottom - sourceTop,
    )
}

internal fun remapCropRect(cropRect: Rect, oldBounds: Rect, newBounds: Rect): Rect? {
    if (oldBounds.width <= 0f ||
        oldBounds.height <= 0f ||
        newBounds.width <= 0f ||
        newBounds.height <= 0f
    ) {
        return null
    }

    val leftFraction = ((cropRect.left - oldBounds.left) / oldBounds.width).coerceIn(0f, 1f)
    val topFraction = ((cropRect.top - oldBounds.top) / oldBounds.height).coerceIn(0f, 1f)
    val rightFraction = ((cropRect.right - oldBounds.left) / oldBounds.width)
        .coerceIn(leftFraction, 1f)
    val bottomFraction = ((cropRect.bottom - oldBounds.top) / oldBounds.height)
        .coerceIn(topFraction, 1f)

    return Rect(
        left = newBounds.left + leftFraction * newBounds.width,
        top = newBounds.top + topFraction * newBounds.height,
        right = newBounds.left + rightFraction * newBounds.width,
        bottom = newBounds.top + bottomFraction * newBounds.height,
    )
}

internal fun computeOutputSize(region: CropRegion, maximum: CropSize?): IntSize {
    if (maximum == null) return IntSize(region.width, region.height)

    val scale = min(
        1.0,
        min(
            maximum.width.toDouble() / region.width,
            maximum.height.toDouble() / region.height,
        ),
    )
    return IntSize(
        width = (region.width * scale).roundToInt().coerceAtLeast(1),
        height = (region.height * scale).roundToInt().coerceAtLeast(1),
    )
}

private const val DEFAULT_CROP_FRACTION = 0.8f
