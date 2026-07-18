package io.github.amirmohammad.imagecropper

/** Encoded format returned after a successful crop. */
public enum class CropOutputFormat {
    PNG,
    JPEG,
}

/** Maximum encoded output dimensions. Aspect ratio is always preserved. */
public data class CropSize(
    public val width: Int,
    public val height: Int,
) {
    init {
        require(width > 0 && height > 0) { "CropSize dimensions must be greater than zero" }
    }
}

/** Options applied to one crop request. */
public data class CropOptions(
    /** Fixed width-to-height ratio, or `null` for free-form cropping. */
    public val aspectRatio: Float? = null,
    /** Encoded format returned to the caller. */
    public val outputFormat: CropOutputFormat = CropOutputFormat.PNG,
    /** JPEG quality from 0 to 100. Ignored for PNG output. */
    public val quality: Int = 95,
    /**
     * Maximum encoded dimensions, preserving aspect ratio. Defaults to a
     * mobile-safe 2048 x 2048; set to `null` only when full resolution is required.
     */
    public val maxOutputSize: CropSize? = CropSize(width = 2048, height = 2048),
) {
    init {
        require(aspectRatio == null || (aspectRatio.isFinite() && aspectRatio > 0f)) {
            "aspectRatio must be finite and greater than zero"
        }
        require(quality in 0..100) { "quality must be between 0 and 100" }
    }
}
