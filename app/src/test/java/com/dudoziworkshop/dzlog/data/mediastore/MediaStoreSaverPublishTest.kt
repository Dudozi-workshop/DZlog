package com.dudoziworkshop.dzlog.data.mediastore

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import com.dudoziworkshop.dzlog.data.template.newBlankTableTemplateState
import com.dudoziworkshop.dzlog.domain.model.MediaImageItem
import com.dudoziworkshop.dzlog.feature.table.model.TableStyleState
import com.dudoziworkshop.dzlog.ui.log.PhotoTableDraft
import com.dudoziworkshop.dzlog.ui.log.PhotoTableScene
import com.dudoziworkshop.dzlog.ui.log.loadTablePhoto
import com.dudoziworkshop.dzlog.ui.log.saveTablePhoto
import com.dudoziworkshop.dzlog.ui.log.tableCopyName
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.FileNotFoundException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaStoreSaverPublishTest {
    private lateinit var provider: TestMediaProvider
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val saver = MediaStoreSaverImpl()

    @Before fun setUp() {
        provider = TestMediaProvider()
        ShadowContentResolver.registerProviderInternal("media", provider)
    }

    @After fun tearDown() {
        provider.outputFile.delete()
    }

    @Test fun successfulPublishReturnsCommittedUriWithoutCleanup() {
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        try {
            val saved = saver.saveJpeg(
                context, bitmap, "Capture_1.jpg", "Pictures/DZlog/", 90
            )
            assertEquals(71L, saved.mediaStoreId)
            assertEquals("Capture_1.jpg", saved.displayName)
            assertEquals(1, provider.publishCalls)
            assertEquals(0, provider.deleted.size)
            // Robolectric does not guarantee JPEG bytes from Bitmap.compress; real JPEG bytes are checked by emulator E2E.
        } finally {
            bitmap.recycle()
        }
    }

    @Test fun updateZeroMustFailAndDeleteThePendingMediaItem() {
        provider.publishRows = 0
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        try {
            assertThrows(IllegalStateException::class.java) {
                saver.saveJpeg(
                    context, bitmap, "Capture_2.jpg", "Pictures/DZlog/", 90
                )
            }
            assertEquals(1, provider.publishCalls)
            assertEquals(listOf(71L), provider.deleted)
        } finally {
            bitmap.recycle()
        }
    }

    @Test fun publishExceptionMustFailAndCleanUp() {
        provider.failPublish = true
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        try {
            assertThrows(IllegalStateException::class.java) {
                saver.saveJpeg(
                    context, bitmap, "Capture_3.jpg", "Pictures/DZlog/", 90
                )
            }
            assertEquals(listOf(71L), provider.deleted)
        } finally {
            bitmap.recycle()
        }
    }

    @Test fun cleanupZeroRowsKeepsPublishFailureAndReportsOrphanRisk() {
        provider.publishRows = 0
        provider.deleteRows = 0
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        try {
            val failure = assertThrows(IllegalStateException::class.java) {
                saver.saveJpeg(context, bitmap, "pending-1.jpg", "Pictures/DZlog/", 90)
            }
            assertEquals(1, provider.publishCalls)
            assertEquals(listOf(71L), provider.deleted)
            assertEquals(1, failure.suppressed.size)
            assertTrue(failure.suppressed.single().message.orEmpty().contains("cleanup removed no pending item"))
        } finally {
            bitmap.recycle()
        }
    }

    @Test fun deleteExceptionIsSuppressedWithoutReplacingPublishFailure() {
        provider.publishRows = 0
        provider.failDelete = true
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        try {
            val failure = assertThrows(IllegalStateException::class.java) {
                saver.saveJpeg(context, bitmap, "pending-2.jpg", "Pictures/DZlog/", 90)
            }
            assertTrue(failure.message.orEmpty().contains("publish failed"))
            assertEquals(1, provider.publishCalls)
            assertEquals(1, failure.suppressed.size)
            assertTrue(failure.suppressed.single() is SecurityException)
        } finally {
            bitmap.recycle()
        }
    }

    @Test fun sharedNameChecksBothPathsAndUnpublishedReservations() {
        val result = "Pictures/DZlog/Test/"
        val original = result + "original/"
        provider.existing[original] = listOf("오_1.jpg")
        val paths = listOf(result, original)
        fun pick(folders: List<String>, pending: Set<String> = emptySet()) =
            resolveCaptureDisplayName(context.contentResolver, folders, "오_1.jpg", pending)
        assertEquals("오_1 (2).jpg", pick(paths))
        assertEquals("오_1.jpg", pick(listOf(result)))
        provider.existing[result] = listOf("오_1 (2).jpg", "오X1 (4).jpg")
        assertEquals("오_1 (4).jpg", pick(paths, setOf("오_1 (3).jpg")))
        provider.unreadable = true
        assertThrows(IllegalStateException::class.java) { pick(paths) }
    }

    @Test fun galleryCopyPublishesFullSizeWithoutWritingOrDeletingSource() = runBlocking {
        val source = File.createTempFile("dzlog-source-", ".jpg")
        try {
            val bitmap = Bitmap.createBitmap(2000, 1080, Bitmap.Config.ARGB_8888)
            source.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            bitmap.recycle()
            val bytes = source.readBytes()
            val path = "Pictures/DZlog/"
            val item = MediaImageItem(42, Uri.fromFile(source), "현장_007.jpg", path, 1735000000)
            val photo = loadTablePhoto(context, item)
            assertEquals(1735000000000L, photo.taken.time)
            assertTrue(photo.fallbackTime)
            assertTrue(photo.bitmap.width < photo.width)
            val draft = PhotoTableDraft("a", "기록", newBlankTableTemplateState(2, 2), TableStyleState(),
                7, 3, true, true)
            val scene = PhotoTableScene(photo.width, photo.height, draft, draft.resolve(photo.taken, 0))
            val name = tableCopyName(item.displayName)
            provider.existing[path] = listOf(item.displayName, name)
            // Route the resolver's output stream to the file associated with this provider's new row.
            val destination = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, 71L)
            org.robolectric.Shadows.shadowOf(context.contentResolver).registerOutputStreamSupplier(destination) {
                provider.outputFile.outputStream()
            }
            val saved = saveTablePhoto(context, item, photo, scene, name, path)
            assertEquals("현장_007_표 (1).jpg", saved.displayName)
            assertEquals(71L, saved.id)
            assertEquals(1, provider.publishCalls)
            assertTrue(provider.deleted.isEmpty())
            // Parse dimensions from the JPEG stream, independently of the path-based bitmap shadow.
            val jpeg = androidx.exifinterface.media.ExifInterface(provider.outputFile)
            assertEquals(2000, jpeg.getAttributeInt(androidx.exifinterface.media.ExifInterface.TAG_IMAGE_WIDTH, -1))
            assertEquals(1080, jpeg.getAttributeInt(androidx.exifinterface.media.ExifInterface.TAG_IMAGE_LENGTH, -1))
            org.junit.Assert.assertArrayEquals(bytes, source.readBytes())
        } finally {
            source.delete()
        }
    }

    @Test fun unreadableFolderCannotBeTreatedAsAnEmptyFolder() {
        provider.unreadable = true
        assertThrows(IllegalStateException::class.java) {
            com.dudoziworkshop.dzlog.ui.log.resolveCopyDestination(
                context.contentResolver, "Pictures/DZlog/", "현장_007_표.jpg")
        }
        assertEquals(0, provider.publishCalls)
    }

    private class TestMediaProvider : ContentProvider() {
        var insertedName: String? = null
        var unreadable = false
        val existing = mutableMapOf<String, List<String>>()
        val outputFile: File = File.createTempFile("dzlog-publish-test-", ".jpg")
        var publishRows = 1
        var failPublish = false
        var failDelete = false
        var deleteRows = 1
        var publishCalls = 0
        val deleted = mutableListOf<Long>()

        override fun onCreate() = true
        override fun getType(uri: Uri) = "image/jpeg"
        override fun query(
            uri: Uri, projection: Array<out String>?, selection: String?,
            selectionArgs: Array<out String>?, sortOrder: String?
        ): Cursor? {
            if (unreadable) return null
            return MatrixCursor(requireNotNull(projection)).apply {
                val names = if (selectionArgs == null) listOfNotNull(insertedName)
                    else existing[selectionArgs.first()].orEmpty()
                names.forEach { addRow(arrayOf<Any>(it)) }
            }
        }

        override fun insert(uri: Uri, values: ContentValues?): Uri {
            insertedName = values?.getAsString(MediaStore.Images.Media.DISPLAY_NAME)
            return ContentUris.withAppendedId(uri, 71L)
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            if (uri.lastPathSegment != "71") throw FileNotFoundException(uri.toString())
            return ParcelFileDescriptor.open(
                outputFile,
                ParcelFileDescriptor.MODE_CREATE or
                    ParcelFileDescriptor.MODE_TRUNCATE or
                    ParcelFileDescriptor.MODE_WRITE_ONLY
            )
        }

        override fun update(
            uri: Uri, values: ContentValues?, selection: String?,
            selectionArgs: Array<out String>?
        ): Int {
            publishCalls++
            if (failPublish) throw IllegalStateException("Provider publish failed")
            return publishRows
        }

        override fun delete(
            uri: Uri, selection: String?, selectionArgs: Array<out String>?
        ): Int {
            deleted += ContentUris.parseId(uri)
            if (failDelete) throw SecurityException("delete denied")
            return deleteRows
        }
    }
}
