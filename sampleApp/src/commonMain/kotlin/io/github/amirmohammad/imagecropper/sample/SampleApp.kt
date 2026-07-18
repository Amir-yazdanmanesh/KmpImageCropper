package io.github.amirmohammad.imagecropper.sample

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.amirmohammad.imagecropper.CropOptions
import io.github.amirmohammad.imagecropper.CropOutputFormat
import io.github.amirmohammad.imagecropper.CropResult
import io.github.amirmohammad.imagecropper.CropSize
import io.github.amirmohammad.imagecropper.ImageCropperDialog
import io.github.amirmohammad.imagecropper.rememberImageCropperState
import io.github.amirmohammad.imagecropper.sample.resources.Res
import org.jetbrains.compose.resources.decodeToImageBitmap

private val SampleColors = lightColorScheme(
    primary = Color(0xFF2855D9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE5FF),
    background = Color(0xFFF7F8FC),
    surface = Color.White,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun SampleApp() {
    val cropper = rememberImageCropperState()
    var originalBytes by remember { mutableStateOf<ByteArray?>(null) }
    var visibleBytes by remember { mutableStateOf<ByteArray?>(null) }
    var selectedPreset by remember { mutableStateOf(AspectPreset.SQUARE) }
    var status by remember { mutableStateOf("Loading bundled test photo…") }

    LaunchedEffect(Unit) {
        runCatching { Res.readBytes("files/sample-photo.png") }
            .onSuccess { bytes ->
                originalBytes = bytes
                visibleBytes = bytes
                status = "Ready. Choose an aspect ratio and crop the photo."
            }
            .onFailure { error ->
                status = "Could not load sample photo: ${error.message ?: "unknown error"}"
            }
    }

    MaterialTheme(colorScheme = SampleColors) {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = "ImageCropper sample",
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                    )
                },
            ) { contentPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(contentPadding)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    PhotoPreview(visibleBytes)

                    Text(
                        text = "Aspect ratio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AspectPreset.entries.forEach { preset ->
                            if (preset == selectedPreset) {
                                Button(
                                    onClick = { selectedPreset = preset },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(preset.label)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { selectedPreset = preset },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(preset.label)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val bytes = visibleBytes ?: return@Button
                            status = "Cropping…"
                            cropper.crop(
                                imageBytes = bytes,
                                options = CropOptions(
                                    aspectRatio = selectedPreset.ratio,
                                    outputFormat = CropOutputFormat.JPEG,
                                    quality = 90,
                                    maxOutputSize = CropSize(width = 1600, height = 1600),
                                ),
                            ) { result ->
                                when (result) {
                                    is CropResult.Success -> {
                                        visibleBytes = result.image.bytes
                                        status = "Crop complete: ${result.image.width} × ${result.image.height} JPEG"
                                    }

                                    CropResult.Cancelled -> {
                                        status = "Crop cancelled."
                                    }

                                    is CropResult.Failure -> {
                                        status = "Crop failed: ${result.reason}"
                                    }
                                }
                            }
                        },
                        enabled = visibleBytes != null && !cropper.isActive,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Open cropper")
                    }

                    OutlinedButton(
                        onClick = {
                            visibleBytes = originalBytes
                            status = "Original sample restored."
                        },
                        enabled = originalBytes != null && !cropper.isActive,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Reset sample photo")
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = status,
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    Text(
                        text = "The photo is bundled with the app. No permissions or network connection are required.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            ImageCropperDialog(state = cropper)
        }
    }
}

@Composable
private fun PhotoPreview(bytes: ByteArray?) {
    val bitmap = remember(bytes) {
        bytes?.let { runCatching { it.decodeToImageBitmap() }.getOrNull() }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFE9ECF5)),
    ) {
        if (bitmap == null) {
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f),
                contentAlignment = Alignment.Center,
            ) {
                Text("Preparing photo…")
            }
        } else {
            Image(
                bitmap = bitmap,
                contentDescription = "Current image crop preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(bitmap.width.toFloat() / bitmap.height.toFloat())
                    .clip(RoundedCornerShape(18.dp)),
            )
        }
    }
}

private enum class AspectPreset(
    val label: String,
    val ratio: Float?,
) {
    FREE(label = "Free", ratio = null),
    SQUARE(label = "1:1", ratio = 1f),
    WIDE(label = "16:9", ratio = 16f / 9f),
}
