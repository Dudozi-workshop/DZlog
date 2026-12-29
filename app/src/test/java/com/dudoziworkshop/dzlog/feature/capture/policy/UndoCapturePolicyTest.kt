package com.dudoziworkshop.dzlog.feature.capture.policy

import android.net.Uri
import com.dudoziworkshop.dzlog.data.template.newBlankTableTemplateState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UndoCapturePolicyTest {

    @Test
    fun onlyVerifiedGalleryIdsRetireTheirPairedShots() {
        fun photo(id: Long) = Uri.parse("content://media/external/images/media/$id")
        val stack = mutableListOf(listOf(photo(10), photo(11)), listOf(photo(110), photo(111)))
        val before = stack.toList()
        val template = newBlankTableTemplateState(1, 1)
        val history = CapturePhraseUndoHistory()
        for (group in stack) {
            history.record("t", group.map(Uri::toString), template, template)
        }
        fun eligible(i: Int) =
            history.canUndo(stack[i].map(Uri::toString), "t", null, template)

        UndoCapturePolicy.invalidateGalleryChanges(stack, emptySet(), history)
        assertTrue(eligible(0))
        assertTrue(eligible(1))
        // Both pairs were selected, but only photo 11 was successfully changed.
        UndoCapturePolicy.invalidateGalleryChanges(stack, setOf(11L, 999L), history)
        assertFalse(eligible(0))
        assertFalse(history.canUndo(listOf(photo(10).toString()), "t", null, template))
        assertTrue(eligible(1))
        assertEquals(before, stack)
        assertFalse(history.hasIncompleteDeletion())
    }

    @Test
    fun push_capture_stores_one_batch_per_capture() {
        val stack = mutableListOf<List<Uri>>()

        UndoCapturePolicy.pushCapture(
            stack = stack,
            captureUris = listOf(Uri.parse("content://test/1"), Uri.parse("content://test/2"))
        )

        assertEquals(1, stack.size)
        assertEquals(
            listOf(Uri.parse("content://test/1"), Uri.parse("content://test/2")),
            stack.first()
        )
    }

    @Test
    fun consume_latest_capture_returns_last_batch_and_removes_it() {
        val stack = mutableListOf(
            listOf(Uri.parse("content://test/1")),
            listOf(Uri.parse("content://test/2"), Uri.parse("content://test/3"))
        )

        val consumed = UndoCapturePolicy.consumeLatestCapture(stack)

        assertEquals(listOf(Uri.parse("content://test/2"), Uri.parse("content://test/3")), consumed)
        assertEquals(listOf(listOf(Uri.parse("content://test/1"))), stack)
    }

    @Test
    fun restore_capture_appends_batch_back() {
        val stack = mutableListOf(listOf(Uri.parse("content://test/1")))

        UndoCapturePolicy.restoreCapture(
            stack = stack,
            captureUris = listOf(Uri.parse("content://test/2"), Uri.parse("content://test/3"))
        )

        assertEquals(
            listOf(
                listOf(Uri.parse("content://test/1")),
                listOf(Uri.parse("content://test/2"), Uri.parse("content://test/3"))
            ),
            stack
        )
    }

    @Test
    fun push_capture_ignores_empty_or_uri_empty_values() {
        val stack = mutableListOf<List<Uri>>()

        UndoCapturePolicy.pushCapture(stack, listOf(Uri.EMPTY, Uri.EMPTY))

        assertTrue(stack.isEmpty())
    }
}
