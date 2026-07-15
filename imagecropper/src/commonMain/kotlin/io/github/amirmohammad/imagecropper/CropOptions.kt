package io.github.amirmohammad.imagecropper

/** Encoded format returned after a successful crop. */
public enum class CropOutputFormat {
    PNG,
    JPEG,
}

/** Options applied to one crop request. */
public data class CropOptions(
    /** Fixed width-to-height ratio, or `null` for free-form cropping. */
    val aspectRatio: Float? = null,
    /** Encoded format returned to the caller. */
    val outputFormat: CropOutputFormat = CropOutputFormat.PNG,
    /** JPEG quality from 0 to 100. Ignored for PNG output. */
    val quality: Int = 95,
) {
    init {
        require(aspectRatio == null || (aspectRatio.isFinite() && aspectRatio > 0f)) {
            "aspectRatio must be finite and greater than zero"
        }
        require(quality in 0..100) { "quality must be between 0 and 100" }
    }
}
