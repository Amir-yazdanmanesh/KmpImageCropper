package io.github.amirmohammad.imagecropper

/** Why a crop request could not produce an image. */
public enum class CropFailure {
    INVALID_IMAGE,
    PROCESSING_FAILED,
}

/** Encoded result plus its pixel dimensions and format. */
public class CroppedImage(
    public val bytes: ByteArray,
    public val width: Int,
    public val height: Int,
    public val format: CropOutputFormat,
)

/** Terminal result delivered exactly once for each crop request. */
public sealed interface CropResult {
    public data class Success(val image: CroppedImage) : CropResult

    public data object Cancelled : CropResult

    public data class Failure(val reason: CropFailure) : CropResult
}
