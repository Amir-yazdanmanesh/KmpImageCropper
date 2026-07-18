package io.github.amirmohammad.imagecropper.internal

import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals

class ImageOrientationTest {
    private val rawSize = IntSize(400, 300)

    @Test
    fun `all orientations map their full image to raw bounds`() {
        ImageOrientation.entries.forEach { orientation ->
            val info = SourceImageInfo(rawSize, orientation)
            val fullOriented = CropRegion(
                left = 0,
                top = 0,
                width = info.orientedSize.width,
                height = info.orientedSize.height,
            )

            assertEquals(
                CropRegion(left = 0, top = 0, width = 400, height = 300),
                mapOrientedRegionToRaw(fullOriented, info),
                orientation.name,
            )
        }
    }

    @Test
    fun `rotated crop maps to raw pixel coordinates`() {
        val source = SourceImageInfo(rawSize, ImageOrientation.ROTATE_90)

        val result = mapOrientedRegionToRaw(
            region = CropRegion(left = 20, top = 40, width = 100, height = 80),
            source = source,
        )

        assertEquals(CropRegion(left = 40, top = 180, width = 80, height = 100), result)
    }
}
