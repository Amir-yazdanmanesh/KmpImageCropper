package io.github.amirmohammad.imagecropper

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals

class CropResizeTest {
    private val bounds = Rect(0f, 0f, 100f, 100f)

    @Test
    fun movingCropAreaIsClampedToImageBounds() {
        val result = resizeCropRect(
            crop = Rect(20f, 20f, 80f, 80f),
            handle = CropHandle.MOVE,
            delta = Offset(40f, -40f),
            bounds = bounds,
            minimumSize = 10f,
            aspectRatio = null,
        )

        assertEquals(Rect(40f, 0f, 100f, 60f), result)
    }

    @Test
    fun freeformResizePreservesMinimumSize() {
        val result = resizeCropRect(
            crop = Rect(20f, 20f, 80f, 80f),
            handle = CropHandle.TOP_LEFT,
            delta = Offset(100f, 100f),
            bounds = bounds,
            minimumSize = 16f,
            aspectRatio = null,
        )

        assertEquals(Rect(64f, 64f, 80f, 80f), result)
    }

    @Test
    fun fixedRatioResizeKeepsRatioAndBounds() {
        val result = resizeCropRect(
            crop = Rect(20f, 20f, 80f, 80f),
            handle = CropHandle.BOTTOM_RIGHT,
            delta = Offset(0f, 40f),
            bounds = bounds,
            minimumSize = 10f,
            aspectRatio = 1f,
        )

        assertEquals(Rect(20f, 20f, 100f, 100f), result)
    }
}
