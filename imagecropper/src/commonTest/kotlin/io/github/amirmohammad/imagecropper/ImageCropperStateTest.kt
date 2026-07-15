package io.github.amirmohammad.imagecropper

import androidx.compose.ui.graphics.ImageBitmap
import io.github.amirmohammad.imagecropper.internal.CropRegion
import io.github.amirmohammad.imagecropper.internal.ImageCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ImageCropperStateTest {
    @Test
    fun `empty input fails without opening dialog`() = runTest {
        val state = ImageCropperState(FakeImageCodec(), this)
        var result: CropResult? = null

        state.crop(ByteArray(0)) { result = it }

        assertEquals(CropResult.Failure(CropFailure.INVALID_IMAGE), result)
        assertFalse(state.isActive)
    }

    @Test
    fun `new request cancels previous request`() = runTest {
        val state = ImageCropperState(FakeImageCodec(), this)
        var firstResult: CropResult? = null

        state.crop(byteArrayOf(1)) { firstResult = it }
        state.crop(byteArrayOf(2)) {}

        assertEquals(CropResult.Cancelled, firstResult)
        assertTrue(state.isActive)
    }

    @Test
    fun `confirmed region returns encoded image metadata`() = runTest {
        val state = ImageCropperState(FakeImageCodec(), this)
        var result: CropResult? = null
        state.crop(
            imageBytes = byteArrayOf(1),
            options = CropOptions(outputFormat = CropOutputFormat.JPEG),
        ) { result = it }
        val session = requireNotNull(state.activeSession)

        state.confirm(session, CropRegion(left = 2, top = 3, width = 40, height = 50))
        advanceUntilIdle()

        val success = assertIs<CropResult.Success>(result)
        assertEquals(byteArrayOf(9, 8, 7).toList(), success.image.bytes.toList())
        assertEquals(40, success.image.width)
        assertEquals(50, success.image.height)
        assertEquals(CropOutputFormat.JPEG, success.image.format)
        assertFalse(state.isActive)
    }
}

private class FakeImageCodec : ImageCodec {
    override fun decode(bytes: ByteArray): ImageBitmap? = null

    override suspend fun crop(
        bytes: ByteArray,
        region: CropRegion,
        options: CropOptions,
    ): ByteArray = byteArrayOf(9, 8, 7)
}
