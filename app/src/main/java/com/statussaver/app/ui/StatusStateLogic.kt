package com.statussaver.app.ui

import androidx.annotation.StringRes
import com.statussaver.app.R
import java.net.URLEncoder

enum class SavedFilter(@StringRes val labelRes: Int) {
    ALL(R.string.filter_all),
    PHOTOS(R.string.tab_photos),
    VIDEOS(R.string.tab_videos)
}

enum class SavedSort(@StringRes val labelRes: Int) {
    NEWEST(R.string.sort_newest),
    OLDEST(R.string.sort_oldest),
    LARGEST(R.string.sort_largest)
}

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

    fun <T> filterAndSortSaved(
        items: List<T>,
        filter: SavedFilter,
        sort: SavedSort,
        isVideoSelector: (T) -> Boolean,
        lastModifiedSelector: (T) -> Long,
        sizeSelector: (T) -> Long
    ): List<T> {
        val filtered = when (filter) {
            SavedFilter.ALL -> items
            SavedFilter.PHOTOS -> items.filter { !isVideoSelector(it) }
            SavedFilter.VIDEOS -> items.filter { isVideoSelector(it) }
        }
        return when (sort) {
            SavedSort.NEWEST -> filtered.sortedByDescending(lastModifiedSelector)
            SavedSort.OLDEST -> filtered.sortedBy(lastModifiedSelector)
            SavedSort.LARGEST -> filtered.sortedByDescending(sizeSelector)
        }
    }

    fun normalizePhoneNumber(countryCodeInput: String, rawPhoneInput: String): String? {
        val countryCode = countryCodeInput.filter(Char::isDigit).trimStart('0').ifEmpty { "62" }
        val trimmed = rawPhoneInput.trim()
        if (trimmed.isEmpty()) return null

        val normalized = if (trimmed.startsWith("+")) {
            trimmed.filter(Char::isDigit).trimStart('0')
        } else {
            val digits = trimmed.filter(Char::isDigit)
            if (digits.isEmpty()) return null
            when {
                digits.startsWith("00") -> digits.dropWhile { it == '0' }
                digits.startsWith("0") -> {
                    val local = digits.dropWhile { it == '0' }
                    if (local.isEmpty()) return null
                    countryCode + local
                }
                digits.startsWith(countryCode) && digits.length > countryCode.length + 5 -> digits
                else -> countryCode + digits
            }
        }

        return normalized.takeIf { it.length in 7..15 }
    }

    fun buildWhatsAppChatUrl(normalizedPhone: String, message: String): String {
        val base = "https://api.whatsapp.com/send?phone=$normalizedPhone"
        val trimmedMessage = message.trim()
        if (trimmedMessage.isEmpty()) return base
        val encoded = URLEncoder.encode(trimmedMessage, "UTF-8")
        return "$base&text=$encoded"
    }
}
