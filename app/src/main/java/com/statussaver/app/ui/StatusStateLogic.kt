package com.statussaver.app.ui

data class BatchSaveSummary(
    val newlySavedCount: Int,
    val alreadyExistedCount: Int,
    val failedCount: Int
)

object StatusStateLogic {

    fun <T> toggleSelection(currentSelection: Set<T>, key: T): Set<T> {
        return if (key in currentSelection) {
            currentSelection - key
        } else {
            currentSelection + key
        }
    }

    fun <T> selectAllOrClear(currentSelection: Set<T>, allKeys: List<T>): Set<T> {
        if (allKeys.isEmpty()) return emptySet()
        val allSet = allKeys.toSet()
        return if (currentSelection.containsAll(allSet)) {
            emptySet()
        } else {
            allSet
        }
    }
}
