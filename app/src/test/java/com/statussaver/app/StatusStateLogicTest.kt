package com.statussaver.app

import com.statussaver.app.ui.SavedFilter
import com.statussaver.app.ui.SavedSort
import com.statussaver.app.ui.StatusStateLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatusStateLogicTest {

    private data class FakeMedia(
        val id: String,
        val isVideo: Boolean,
        val lastModified: Long,
        val size: Long
    )

    @Test
    fun toggleSelection_addsAndRemovesItemsCorrectly() {
        val step1 = StatusStateLogic.toggleSelection(emptySet(), "a")
        assertEquals(setOf("a"), step1)

        val step2 = StatusStateLogic.toggleSelection(step1, "b")
        assertEquals(setOf("a", "b"), step2)

        val step3 = StatusStateLogic.toggleSelection(step2, "a")
        assertEquals(setOf("b"), step3)
    }

    @Test
    fun selectAllOrClear_selectsAllWhenPartialAndClearsWhenAllSelected() {
        val items = listOf("a", "b", "c")

        val allSelected = StatusStateLogic.selectAllOrClear(setOf("a"), items)
        assertEquals(setOf("a", "b", "c"), allSelected)

        val cleared = StatusStateLogic.selectAllOrClear(allSelected, items)
        assertEquals(emptySet<String>(), cleared)

        assertEquals(emptySet<String>(), StatusStateLogic.selectAllOrClear(setOf("a"), emptyList()))
    }

    @Test
    fun filterAndSortSaved_filtersMediaTypeAndSortsCorrectly() {
        val items = listOf(
            FakeMedia("img_old_small", isVideo = false, lastModified = 100L, size = 200L),
            FakeMedia("vid_mid_large", isVideo = true, lastModified = 200L, size = 900L),
            FakeMedia("img_new_med", isVideo = false, lastModified = 300L, size = 500L)
        )

        val allNewest = StatusStateLogic.filterAndSortSaved(
            items = items,
            filter = SavedFilter.ALL,
            sort = SavedSort.NEWEST,
            isVideoSelector = { it.isVideo },
            lastModifiedSelector = { it.lastModified },
            sizeSelector = { it.size }
        ).map { it.id }
        assertEquals(listOf("img_new_med", "vid_mid_large", "img_old_small"), allNewest)

        val allOldest = StatusStateLogic.filterAndSortSaved(
            items = items,
            filter = SavedFilter.ALL,
            sort = SavedSort.OLDEST,
            isVideoSelector = { it.isVideo },
            lastModifiedSelector = { it.lastModified },
            sizeSelector = { it.size }
        ).map { it.id }
        assertEquals(listOf("img_old_small", "vid_mid_large", "img_new_med"), allOldest)

        val allLargest = StatusStateLogic.filterAndSortSaved(
            items = items,
            filter = SavedFilter.ALL,
            sort = SavedSort.LARGEST,
            isVideoSelector = { it.isVideo },
            lastModifiedSelector = { it.lastModified },
            sizeSelector = { it.size }
        ).map { it.id }
        assertEquals(listOf("vid_mid_large", "img_new_med", "img_old_small"), allLargest)

        val photosOnly = StatusStateLogic.filterAndSortSaved(
            items = items,
            filter = SavedFilter.PHOTOS,
            sort = SavedSort.NEWEST,
            isVideoSelector = { it.isVideo },
            lastModifiedSelector = { it.lastModified },
            sizeSelector = { it.size }
        ).map { it.id }
        assertEquals(listOf("img_new_med", "img_old_small"), photosOnly)

        val videosOnly = StatusStateLogic.filterAndSortSaved(
            items = items,
            filter = SavedFilter.VIDEOS,
            sort = SavedSort.NEWEST,
            isVideoSelector = { it.isVideo },
            lastModifiedSelector = { it.lastModified },
            sizeSelector = { it.size }
        ).map { it.id }
        assertEquals(listOf("vid_mid_large"), videosOnly)
    }

    @Test
    fun normalizePhoneNumber_handlesLocalInternationalAndInvalidInputs() {
        assertEquals("628123456789", StatusStateLogic.normalizePhoneNumber("62", "08123456789"))
        assertEquals("628123456789", StatusStateLogic.normalizePhoneNumber("62", "+62 812-3456-789"))
        assertEquals("628123456789", StatusStateLogic.normalizePhoneNumber("62", "628123456789"))
        assertEquals("628123456789", StatusStateLogic.normalizePhoneNumber("62", "8123456789"))
        assertEquals("628123456789", StatusStateLogic.normalizePhoneNumber("62", "00628123456789"))
        assertEquals("628123456789", StatusStateLogic.normalizePhoneNumber("00", "08123456789"))
        assertEquals("628123456789", StatusStateLogic.normalizePhoneNumber("62", "+00628123456789"))
        assertEquals("14155552671", StatusStateLogic.normalizePhoneNumber("1", "(415) 555-2671"))

        assertNull(StatusStateLogic.normalizePhoneNumber("62", ""))
        assertNull(StatusStateLogic.normalizePhoneNumber("62", "   "))
        assertNull(StatusStateLogic.normalizePhoneNumber("62", "00000000"))
        assertNull(StatusStateLogic.normalizePhoneNumber("62", "123"))
        assertNull(StatusStateLogic.normalizePhoneNumber("62", "+1234567890123456"))
    }

    @Test
    fun buildWhatsAppChatUrl_buildsExpectedUrlWithOptionalMessage() {
        assertEquals(
            "https://api.whatsapp.com/send?phone=628123456789",
            StatusStateLogic.buildWhatsAppChatUrl("628123456789", "   ")
        )
        assertEquals(
            "https://api.whatsapp.com/send?phone=628123456789&text=Halo+bang%21",
            StatusStateLogic.buildWhatsAppChatUrl("628123456789", " Halo bang! ")
        )
    }
}
