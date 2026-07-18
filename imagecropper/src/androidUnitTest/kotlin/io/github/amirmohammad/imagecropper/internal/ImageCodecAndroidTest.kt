package io.github.amirmohammad.imagecropper.internal

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import androidx.compose.ui.unit.IntSize
import io.github.amirmohammad.imagecropper.CropOptions
import io.github.amirmohammad.imagecropper.CropOutputFormat
import io.github.amirmohammad.imagecropper.CropSize
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImageCodecAndroidTest {
    private val codec: ImageCodec = createPlatformImageCodec()

    @Test
    fun decodeBoundsPreviewButKeepsFullSourceSize() {
        val decoded = assertNotNull(codec.decode(createPng(400, 200), 100))

        assertEquals(IntSize(400, 200), decoded.sourceSize)
        assertEquals(100, decoded.bitmap.width)
        assertEquals(50, decoded.bitmap.height)

        decoded.release()
        decoded.release()
    }

    @Test
    fun decodeAppliesExifOrientationBeforeBoundingPreview() {
        val file = Files.createTempFile("imagecropper-orientation", ".jpg").toFile()
        try {
            file.writeBytes(createJpeg(400, 200))
            ExifInterface(file.absolutePath).apply {
                setAttribute(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_ROTATE_90.toString(),
                )
                saveAttributes()
            }

            val decoded = assertNotNull(codec.decode(file.readBytes(), 100))
            assertEquals(IntSize(200, 400), decoded.sourceSize)
            assertEquals(50, decoded.bitmap.width)
            assertEquals(100, decoded.bitmap.height)
            decoded.release()
        } finally {
            file.delete()
        }
    }

    @Test
    fun cropUsesRequestedOutputBoundAndReportsEncodedDimensions() = runTest {
        val encoded = codec.crop(
            bytes = createPng(400, 200),
            region = CropRegion(left = 100, top = 0, width = 200, height = 200),
            options = CropOptions(
                outputFormat = CropOutputFormat.PNG,
                maxOutputSize = CropSize(50, 50),
            ),
        )

        assertEquals(50, encoded.width)
        assertEquals(50, encoded.height)
        assertFalse(encoded.bytes.isEmpty())
        val bitmap = assertNotNull(
            BitmapFactory.decodeByteArray(encoded.bytes, 0, encoded.bytes.size),
        )
        assertEquals(50, bitmap.width)
        assertEquals(50, bitmap.height)
        bitmap.recycle()
    }
}

private fun createPng(width: Int, height: Int): ByteArray {
    return createBitmapBytes(width, height, Bitmap.CompressFormat.PNG)
}

private fun createJpeg(width: Int, height: Int): ByteArray {
    return createBitmapBytes(width, height, Bitmap.CompressFormat.JPEG)
}

private fun createBitmapBytes(
    width: Int,
    height: Int,
    format: Bitmap.CompressFormat,
): ByteArray {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    return try {
        ByteArrayOutputStream().use { output ->
            check(bitmap.compress(format, 100, output))
            output.toByteArray()
        }
    } finally {
        bitmap.recycle()
    }
}
