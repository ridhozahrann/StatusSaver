package com.statussaver.app

import com.statussaver.app.ui.StatusStateLogic
import org.junit.Assert.assertEquals
import org.junit.Test

class StatusStateLogicTest {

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
}
