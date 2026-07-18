package io.github.amirmohammad.imagecropper

import io.github.amirmohammad.imagecropper.internal.CropRegion
import io.github.amirmohammad.imagecropper.internal.DecodedImage
import io.github.amirmohammad.imagecropper.internal.EncodedImage
import io.github.amirmohammad.imagecropper.internal.ImageCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext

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
    fun `reentrant cancellation callback cannot overwrite its replacement`() = runTest {
        val state = ImageCropperState(FakeImageCodec(), this)
        var firstResult: CropResult? = null
        var secondResult: CropResult? = null
        var thirdResult: CropResult? = null

        state.crop(byteArrayOf(1)) { result ->
            firstResult = result
            if (result == CropResult.Cancelled) {
                state.crop(byteArrayOf(3)) { thirdResult = it }
            }
        }
        state.crop(byteArrayOf(2)) { secondResult = it }

        assertEquals(CropResult.Cancelled, firstResult)
        assertEquals(CropResult.Cancelled, secondResult)
        assertTrue(state.isActive)

        state.cancel()
        assertEquals(CropResult.Cancelled, thirdResult)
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

    @Test
    fun `scope cancellation completes active processing request`() = runTest {
        val parent = SupervisorJob()
        val state = ImageCropperState(
            imageCodec = CancellableImageCodec(),
            coroutineScope = CoroutineScope(coroutineContext + parent),
        )
        var result: CropResult? = null
        state.crop(byteArrayOf(1)) { result = it }
        val session = requireNotNull(state.activeSession)
        state.confirm(session, CropRegion(left = 0, top = 0, width = 10, height = 10))

        parent.cancel()
        advanceUntilIdle()

        assertEquals(CropResult.Cancelled, result)
        assertFalse(state.isActive)
    }

    @Test
    fun `cancelled preview decode releases image before adoption`() = runTest {
        var releases = 0
        var adopted = false
        val started = CompletableDeferred<Unit>()
        val finishDecode = CompletableDeferred<Unit>()
        val decoded = Any()
        val job = launch {
            decodePreviewWithOwnership(
                dispatcher = StandardTestDispatcher(testScheduler),
                decode = {
                    started.complete(Unit)
                    withContext(NonCancellable) { finishDecode.await() }
                    decoded
                },
                adopt = { adopted = true },
                release = { releases += 1 },
            )
        }

        runCurrent()
        started.await()
        job.cancel()
        finishDecode.complete(Unit)
        advanceUntilIdle()

        assertFalse(adopted)
        assertEquals(1, releases)
    }
}

private class FakeImageCodec : ImageCodec {
    override fun decode(bytes: ByteArray, maxPreviewDimension: Int): DecodedImage? = null

    override suspend fun crop(
        bytes: ByteArray,
        region: CropRegion,
        options: CropOptions,
    ): EncodedImage = EncodedImage(
        bytes = byteArrayOf(9, 8, 7),
        width = region.width,
        height = region.height,
    )
}

private class CancellableImageCodec : ImageCodec {
    override fun decode(bytes: ByteArray, maxPreviewDimension: Int): DecodedImage? = null

    override suspend fun crop(
        bytes: ByteArray,
        region: CropRegion,
        options: CropOptions,
    ): EncodedImage = awaitCancellation()
}
