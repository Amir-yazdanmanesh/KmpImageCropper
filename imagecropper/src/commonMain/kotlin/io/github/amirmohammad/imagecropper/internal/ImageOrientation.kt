package io.github.amirmohammad.imagecropper.internal

import androidx.compose.ui.unit.IntSize

internal enum class ImageOrientation {
    NORMAL,
    FLIP_HORIZONTAL,
    ROTATE_180,
    FLIP_VERTICAL,
    TRANSPOSE,
    ROTATE_90,
    TRANSVERSE,
    ROTATE_270,
}

internal data class SourceImageInfo(
    val rawSize: IntSize,
    val orientation: ImageOrientation,
) {
    val orientedSize: IntSize
        get() = if (orientation.swapsDimensions) {
            IntSize(rawSize.height, rawSize.width)
        } else {
            rawSize
        }
}

internal val ImageOrientation.swapsDimensions: Boolean
    get() = this == ImageOrientation.TRANSPOSE ||
        this == ImageOrientation.ROTATE_90 ||
        this == ImageOrientation.TRANSVERSE ||
        this == ImageOrientation.ROTATE_270

internal fun mapOrientedRegionToRaw(region: CropRegion, source: SourceImageInfo): CropRegion {
    val rawWidth = source.rawSize.width
    val rawHeight = source.rawSize.height
    val right = region.left + region.width
    val bottom = region.top + region.height

    return when (source.orientation) {
        ImageOrientation.NORMAL -> region
        ImageOrientation.FLIP_HORIZONTAL -> CropRegion(
            left = rawWidth - right,
            top = region.top,
            width = region.width,
            height = region.height,
        )

        ImageOrientation.ROTATE_180 -> CropRegion(
            left = rawWidth - right,
            top = rawHeight - bottom,
            width = region.width,
            height = region.height,
        )

        ImageOrientation.FLIP_VERTICAL -> CropRegion(
            left = region.left,
            top = rawHeight - bottom,
            width = region.width,
            height = region.height,
        )

        ImageOrientation.TRANSPOSE -> CropRegion(
            left = region.top,
            top = region.left,
            width = region.height,
            height = region.width,
        )

        ImageOrientation.ROTATE_90 -> CropRegion(
            left = region.top,
            top = rawHeight - right,
            width = region.height,
            height = region.width,
        )

        ImageOrientation.TRANSVERSE -> CropRegion(
            left = rawWidth - bottom,
            top = rawHeight - right,
            width = region.height,
            height = region.width,
        )

        ImageOrientation.ROTATE_270 -> CropRegion(
            left = rawWidth - bottom,
            top = region.left,
            width = region.height,
            height = region.width,
        )
    }
}
