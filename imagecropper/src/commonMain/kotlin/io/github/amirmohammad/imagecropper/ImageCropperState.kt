package io.github.amirmohammad.imagecropper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import io.github.amirmohammad.imagecropper.internal.CropRegion
import io.github.amirmohammad.imagecropper.internal.DecodedImage
import io.github.amirmohammad.imagecropper.internal.ImageCodec
import io.github.amirmohammad.imagecropper.internal.createPlatformImageCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** State and command surface for [ImageCropperDialog]. */
@Stable
public class ImageCropperState internal constructor(
    private val imageCodec: ImageCodec,
    private val coroutineScope: CoroutineScope,
) {
    internal var activeSession: CropSession? by mutableStateOf(null)
        private set

    private var nextSessionId: Long = 0
    private var processingJob: Job? = null

    /** Whether a crop request is currently visible or being encoded. */
    public val isActive: Boolean
        get() = activeSession != null

    /**
     * Opens the cropper for encoded PNG or JPEG [imageBytes].
     *
     * Starting another request cancels the previous request. Do not mutate
     * [imageBytes] until [onResult] runs.
     */
    public fun crop(
        imageBytes: ByteArray,
        options: CropOptions = CropOptions(),
        onResult: (CropResult) -> Unit,
    ) {
        val previousSession = activeSession
        val previousJob = processingJob
        processingJob = null

        if (imageBytes.isEmpty()) {
            activeSession = null
            previousJob?.cancel()
            previousSession?.onResult(CropResult.Cancelled)
            onResult(CropResult.Failure(CropFailure.INVALID_IMAGE))
            return
        }

        val nextSession = CropSession(
            id = nextSessionId++,
            imageBytes = imageBytes,
            options = options,
            onResult = onResult,
        )
        activeSession = nextSession
        previousJob?.cancel()
        previousSession?.onResult(CropResult.Cancelled)
    }

    /** Cancels the active request. No-op when the cropper is idle. */
    public fun cancel() {
        val session = activeSession ?: return
        cancel(session)
    }

    internal fun cancel(session: CropSession) {
        if (session !== activeSession) return
        activeSession = null
        processingJob?.cancel()
        processingJob = null
        session.onResult(CropResult.Cancelled)
    }

    internal fun decode(session: CropSession, maxPreviewDimension: Int): DecodedImage? =
        imageCodec.decode(session.imageBytes, maxPreviewDimension)

    internal fun failDecoding(session: CropSession) {
        complete(session, CropResult.Failure(CropFailure.INVALID_IMAGE))
    }

    internal fun confirm(session: CropSession, region: CropRegion) {
        if (session !== activeSession || session.isProcessing) return
        session.isProcessing = true
        val job = coroutineScope.launch(start = CoroutineStart.LAZY) {
            val result = try {
                val encoded = imageCodec.crop(session.imageBytes, region, session.options)
                if (encoded.bytes.isEmpty()) {
                    CropResult.Failure(CropFailure.PROCESSING_FAILED)
                } else {
                    CropResult.Success(
                        CroppedImage(
                            bytes = encoded.bytes,
                            width = encoded.width,
                            height = encoded.height,
                            format = session.options.outputFormat,
                        ),
                    )
                }
            } catch (_: CancellationException) {
                complete(session, CropResult.Cancelled)
                return@launch
            } catch (_: Exception) {
                CropResult.Failure(CropFailure.PROCESSING_FAILED)
            }
            complete(session, result)
        }
        processingJob = job
        job.invokeOnCompletion { cause ->
            if (cause is CancellationException) {
                complete(session, CropResult.Cancelled)
            }
        }
        job.start()
    }

    private fun complete(session: CropSession, result: CropResult) {
        if (session !== activeSession) return
        activeSession = null
        processingJob = null
        session.onResult(result)
    }
}

internal class CropSession(
    val id: Long,
    val imageBytes: ByteArray,
    val options: CropOptions,
    val onResult: (CropResult) -> Unit,
) {
    var isProcessing: Boolean by mutableStateOf(false)
}

/** Creates state backed by native Android or iOS image codecs. */
@Composable
public fun rememberImageCropperState(): ImageCropperState {
    val coroutineScope = rememberCoroutineScope()
    return remember(coroutineScope) {
        ImageCropperState(createPlatformImageCodec(), coroutineScope)
    }
}
