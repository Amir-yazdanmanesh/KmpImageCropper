package io.github.amirmohammad.imagecropper.internal

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import io.github.amirmohammad.imagecropper.CropSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CropGeometryTest {
    @Test
    fun `wide container letterboxes square image`() {
        val display = computeDisplayedImageRect(
            containerSize = IntSize(200, 100),
            imageSize = IntSize(100, 100),
        )

        assertEquals(Rect(50f, 0f, 150f, 100f), display)
    }

    @Test
    fun `zero size returns no displayed or source region`() {
        assertEquals(Rect.Zero, computeDisplayedImageRect(IntSize.Zero, IntSize(100, 100)))
        assertNull(
            mapCropRectToSourcePixels(
                cropRect = Rect.Zero,
                displayedImageRect = Rect.Zero,
                sourceSize = IntSize(100, 100),
            ),
        )
    }

    @Test
    fun `default crop honors requested aspect ratio`() {
        val crop = computeDefaultCropRect(
            displayedImageRect = Rect(0f, 0f, 200f, 200f),
            aspectRatio = 2f,
        )

        assertEquals(160f, crop.width)
        assertEquals(80f, crop.height)
        assertEquals(OffsetCenter, crop.center)
    }

    @Test
    fun `display crop maps to source pixels`() {
        val region = mapCropRectToSourcePixels(
            cropRect = Rect(75f, 25f, 125f, 75f),
            displayedImageRect = Rect(50f, 0f, 150f, 100f),
            sourceSize = IntSize(200, 200),
        )

        assertEquals(CropRegion(50, 50, 100, 100), region)
    }

    @Test
    fun `crop outside image clamps to source bounds`() {
        val region = mapCropRectToSourcePixels(
            cropRect = Rect(-40f, -40f, 140f, 140f),
            displayedImageRect = Rect(0f, 0f, 100f, 100f),
            sourceSize = IntSize(100, 100),
        )

        assertEquals(CropRegion(0, 0, 100, 100), region)
    }

    @Test
    fun `fractional crop rounds outward and keeps selected pixels`() {
        val region = mapCropRectToSourcePixels(
            cropRect = Rect(10.2f, 20.7f, 30.1f, 40.2f),
            displayedImageRect = Rect(0f, 0f, 100f, 100f),
            sourceSize = IntSize(100, 100),
        )

        assertEquals(CropRegion(10, 20, 21, 21), region)
    }

    @Test
    fun `crop remaps across a resized viewport`() {
        val result = remapCropRect(
            cropRect = Rect(25f, 10f, 75f, 90f),
            oldBounds = Rect(0f, 0f, 100f, 100f),
            newBounds = Rect(50f, 20f, 250f, 120f),
        )

        assertEquals(Rect(100f, 30f, 200f, 110f), result)
    }

    @Test
    fun `output size preserves ratio inside maximum`() {
        val result = computeOutputSize(
            region = CropRegion(left = 0, top = 0, width = 4000, height = 2000),
            maximum = CropSize(width = 1000, height = 1000),
        )

        assertEquals(IntSize(1000, 500), result)
    }

    private companion object {
        val OffsetCenter = androidx.compose.ui.geometry.Offset(100f, 100f)
    }
}
