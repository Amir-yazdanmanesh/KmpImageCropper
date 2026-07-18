package io.github.amirmohammad.imagecropper

import kotlin.test.Test
import kotlin.test.assertFailsWith

class CropOptionsTest {
    @Test
    fun `aspect ratio must be finite and positive`() {
        assertFailsWith<IllegalArgumentException> { CropOptions(aspectRatio = 0f) }
        assertFailsWith<IllegalArgumentException> { CropOptions(aspectRatio = Float.NaN) }
        assertFailsWith<IllegalArgumentException> { CropOptions(aspectRatio = Float.POSITIVE_INFINITY) }
    }

    @Test
    fun `quality stays inside encoder range`() {
        assertFailsWith<IllegalArgumentException> { CropOptions(quality = -1) }
        assertFailsWith<IllegalArgumentException> { CropOptions(quality = 101) }
    }

    @Test
    fun `output dimensions must be positive`() {
        assertFailsWith<IllegalArgumentException> { CropSize(0, 100) }
        assertFailsWith<IllegalArgumentException> { CropSize(100, -1) }
    }
}
