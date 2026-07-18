package io.github.amirmohammad.imagecropper

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Visual configuration for [ImageCropperDialog]. */
@Immutable
public data class ImageCropperStyle(
    val backgroundColor: Color = Color.Black,
    val scrimColor: Color = Color.Black.copy(alpha = 0.6f),
    val cropBorderColor: Color = Color.White,
    val gridColor: Color = Color.White.copy(alpha = 0.4f),
    val handleColor: Color = Color.White,
    val confirmButtonColor: Color = Color.White,
    val confirmGlyphColor: Color = Color.Black,
    val cancelButtonColor: Color = Color.White.copy(alpha = 0.25f),
    val cancelGlyphColor: Color = Color.White,
    val loadingColor: Color = Color.White,
    val minimumCropSize: Dp = 56.dp,
    val handleRadius: Dp = 7.dp,
    val handleTouchRadius: Dp = 28.dp,
    val strokeWidth: Dp = 2.dp,
    val actionButtonSize: Dp = 56.dp,
    val actionButtonGap: Dp = 32.dp,
    val actionBottomPadding: Dp = 40.dp,
)

/** Localizable accessibility labels for [ImageCropperDialog]. */
@Immutable
public data class ImageCropperStrings(
    val cancel: String = "Cancel crop",
    val confirm: String = "Confirm crop",
    val processing: String = "Processing image",
    val cropArea: String = "Crop area",
    val moveLeft: String = "Move crop left",
    val moveRight: String = "Move crop right",
    val moveUp: String = "Move crop up",
    val moveDown: String = "Move crop down",
    val enlarge: String = "Enlarge crop",
    val shrink: String = "Shrink crop",
)
