package com.dudoziworkshop.dzlog.ui.log

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.exifinterface.media.ExifInterface
import com.dudoziworkshop.dzlog.data.repository.applyExifOrientation
import com.dudoziworkshop.dzlog.data.template.newBlankTableTemplateState
import com.dudoziworkshop.dzlog.feature.table.model.TableStyleState
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PhotoTableSceneTest {
    @Test fun previewAndExportUseTheSameMergedCellAndBoundsAcrossOrientations() {
        val blank = newBlankTableTemplateState(2, 2)
        val table = blank.copy(cells = blank.cells.mapIndexed { i, cell ->
            if (i == 0) cell.copy(colSpan = 2, rawText = "기록") else cell
        })
        val init = PhotoTableDraft("t", "표", table, TableStyleState(), 1, 3, true, true)
        val preview = init.resolve(Date(), 0)
        for ((w, h) in listOf(960 to 540, 540 to 960, 720 to 720)) {
            for (placement in listOf(PhotoPlacement(0f, 0f, .15f), PhotoPlacement(1f, 1f, .95f), PhotoPlacement())) {
                val scene = PhotoTableScene(w, h, init.copy(placement = placement), preview)
                val b = scene.bounds
                assertTrue("$w x $h $b", b.left >= -.01f && b.top >= -.01f && b.right <= w + .01f && b.bottom <= h + .01f)
                assertEquals(blank.cells.first().cellId, scene.cellAt(b.right - 1f, b.top + 1f))
                assertNull(scene.cellAt(b.right + 2f, b.top + 1f))
                val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                scene.draw(Canvas(image))
                image.recycle()
            }
        }
    }

    @Test fun sourceOrientationIsNormalizedOnlyOnce() {
        val bitmap = Bitmap.createBitmap(120, 60, Bitmap.Config.ARGB_8888)
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)
        val exif = ExifInterface(ByteArrayInputStream(output.toByteArray()))
        exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
        assertSame(bitmap, applyExifOrientation(bitmap, exif))
        for (rotation in listOf(ExifInterface.ORIENTATION_ROTATE_90, ExifInterface.ORIENTATION_ROTATE_270,
            ExifInterface.ORIENTATION_TRANSPOSE, ExifInterface.ORIENTATION_TRANSVERSE)) {
            exif.setAttribute(ExifInterface.TAG_ORIENTATION, rotation.toString())
            val result = applyExifOrientation(bitmap, exif)
            assertEquals(60, result.width)
            assertEquals(120, result.height)
            assertFalse(bitmap.isRecycled)
        }
    }
}
