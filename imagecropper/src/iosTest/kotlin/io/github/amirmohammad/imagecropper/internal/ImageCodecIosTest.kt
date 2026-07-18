package io.github.amirmohammad.imagecropper.internal

import androidx.compose.ui.unit.IntSize
import io.github.amirmohammad.imagecropper.CropOptions
import io.github.amirmohammad.imagecropper.CropSize
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlinx.coroutines.test.runTest

class ImageCodecIosTest {
    private val codec: ImageCodec = createPlatformImageCodec()

    @Test
    fun imageIoCodecDecodesAndCropsPng() = runTest {
        val input = Base64.decode(ONE_PIXEL_PNG)
        val decoded = assertNotNull(codec.decode(input, maxPreviewDimension = 64))

        assertEquals(IntSize(1, 1), decoded.sourceSize)
        assertEquals(1, decoded.bitmap.width)
        assertEquals(1, decoded.bitmap.height)
        decoded.release()

        val encoded = codec.crop(
            bytes = input,
            region = CropRegion(left = 0, top = 0, width = 1, height = 1),
            options = CropOptions(maxOutputSize = CropSize(1, 1)),
        )

        assertEquals(1, encoded.width)
        assertEquals(1, encoded.height)
        val roundTrip = assertNotNull(codec.decode(encoded.bytes, maxPreviewDimension = 64))
        assertEquals(IntSize(1, 1), roundTrip.sourceSize)
        roundTrip.release()
    }
}

private const val ONE_PIXEL_PNG =
    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M/wHwAF/gL+XhN3AAAAAElFTkSuQmCC"
