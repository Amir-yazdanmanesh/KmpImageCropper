package io.github.amirmohammad.imagecropper.consumer

import androidx.compose.runtime.Composable
import io.github.amirmohammad.imagecropper.CropOptions
import io.github.amirmohammad.imagecropper.CropOutputFormat
import io.github.amirmohammad.imagecropper.CropSize
import io.github.amirmohammad.imagecropper.ImageCropperDialog
import io.github.amirmohammad.imagecropper.ImageCropperState

fun publicCropOptions(): CropOptions = CropOptions(
    aspectRatio = 1f,
    outputFormat = CropOutputFormat.JPEG,
    quality = 90,
    maxOutputSize = CropSize(width = 1024, height = 1024),
)

@Composable
fun PublicDialogApi(state: ImageCropperState) {
    ImageCropperDialog(state)
}
