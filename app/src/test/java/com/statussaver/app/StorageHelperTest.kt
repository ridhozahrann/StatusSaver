package com.statussaver.app

import com.statussaver.app.data.WhatsAppSource
import com.statussaver.app.utils.StorageHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageHelperTest {

    @Test
    fun isSupportedStatusFile_acceptsSupportedMediaAndRejectsHiddenOrOtherFiles() {
        assertTrue(StorageHelper.isSupportedStatusFile("IMG_1234.jpg"))
        assertTrue(StorageHelper.isSupportedStatusFile("IMG_1234.JPG"))
        assertTrue(StorageHelper.isSupportedStatusFile("photo.jpeg"))
        assertTrue(StorageHelper.isSupportedStatusFile("graphic.png"))
        assertTrue(StorageHelper.isSupportedStatusFile("sticker.webp"))
        assertTrue(StorageHelper.isSupportedStatusFile("VID_999.mp4"))

        assertFalse(StorageHelper.isSupportedStatusFile(".nomedia"))
        assertFalse(StorageHelper.isSupportedStatusFile(".hidden.jpg"))
        assertFalse(StorageHelper.isSupportedStatusFile("readme.txt"))
        assertFalse(StorageHelper.isSupportedStatusFile("archive.zip"))
        assertFalse(StorageHelper.isSupportedStatusFile(""))
        assertFalse(StorageHelper.isSupportedStatusFile(null))
    }

    @Test
    fun isVideoFile_and_resolveMimeType_returnExpectedValues() {
        assertTrue(StorageHelper.isVideoFile("clip.mp4"))
        assertTrue(StorageHelper.isVideoFile("clip.MP4"))
        assertFalse(StorageHelper.isVideoFile("image.jpg"))

        assertEquals("video/mp4", StorageHelper.resolveMimeType("clip.mp4"))
        assertEquals("image/png", StorageHelper.resolveMimeType("photo.png"))
        assertEquals("image/webp", StorageHelper.resolveMimeType("photo.webp"))
        assertEquals("image/jpeg", StorageHelper.resolveMimeType("photo.jpg"))
        assertEquals("image/png", StorageHelper.resolveMimeType("photo.jpg", "image/png"))
    }

    @Test
    fun formatDuration_formatsSecondsMinutesAndHours() {
        assertEquals("0:00", StorageHelper.formatDuration(0L))
        assertEquals("0:09", StorageHelper.formatDuration(9_000L))
        assertEquals("1:05", StorageHelper.formatDuration(65_000L))
        assertEquals("1:01:01", StorageHelper.formatDuration(3_661_000L))
    }

    @Test
    fun formatFileSize_formatsBytesKilobytesMegabytesAndGigabytes() {
        assertEquals("0 B", StorageHelper.formatFileSize(0L))
        assertEquals("512 B", StorageHelper.formatFileSize(512L))
        assertEquals("1.5 KB", StorageHelper.formatFileSize(1_536L))
        assertEquals("2.50 MB", StorageHelper.formatFileSize(2L * 1024L * 1024L + 512L * 1024L))
        assertEquals("1.50 GB", StorageHelper.formatFileSize(1_610_612_736L))
    }

    @Test
    fun getInitialDocumentId_handlesAndroid11PlusAndLegacyPaths() {
        assertEquals(
            "primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses",
            StorageHelper.getInitialDocumentId(WhatsAppSource.WHATSAPP, sdkInt = 30)
        )
        assertEquals(
            "primary:Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses",
            StorageHelper.getInitialDocumentId(WhatsAppSource.WHATSAPP_BUSINESS, sdkInt = 35)
        )
        assertEquals(
            "primary:WhatsApp/Media/.Statuses",
            StorageHelper.getInitialDocumentId(WhatsAppSource.WHATSAPP, sdkInt = 29)
        )
        assertEquals(
            "primary:WhatsApp Business/Media/.Statuses",
            StorageHelper.getInitialDocumentId(WhatsAppSource.WHATSAPP_BUSINESS, sdkInt = 24)
        )
    }

    @Test
    fun isValidStatusTreeDocumentId_validatesSourceSpecificFoldersAndRejectsWrongPaths() {
        // Valid regular WhatsApp paths (Android 11+, legacy, and parent Media fallback)
        assertTrue(
            StorageHelper.isValidStatusTreeDocumentId(
                "primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses",
                WhatsAppSource.WHATSAPP
            )
        )
        assertTrue(
            StorageHelper.isValidStatusTreeDocumentId(
                "primary:WhatsApp/Media/.Statuses",
                WhatsAppSource.WHATSAPP
            )
        )
        assertTrue(
            StorageHelper.isValidStatusTreeDocumentId(
                "primary:Android/media/com.whatsapp/WhatsApp/Media",
                WhatsAppSource.WHATSAPP
            )
        )

        // Valid WA Business paths
        assertTrue(
            StorageHelper.isValidStatusTreeDocumentId(
                "primary:Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses",
                WhatsAppSource.WHATSAPP_BUSINESS
            )
        )
        assertTrue(
            StorageHelper.isValidStatusTreeDocumentId(
                "primary:WhatsApp Business/Media/.Statuses",
                WhatsAppSource.WHATSAPP_BUSINESS
            )
        )

        // Cross-source mismatches must be rejected
        assertFalse(
            StorageHelper.isValidStatusTreeDocumentId(
                "primary:Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses",
                WhatsAppSource.WHATSAPP
            )
        )
        assertFalse(
            StorageHelper.isValidStatusTreeDocumentId(
                "primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses",
                WhatsAppSource.WHATSAPP_BUSINESS
            )
        )

        // Root / unrelated folders must be rejected
        assertFalse(StorageHelper.isValidStatusTreeDocumentId("primary:", WhatsAppSource.WHATSAPP))
        assertFalse(StorageHelper.isValidStatusTreeDocumentId("primary:Download", WhatsAppSource.WHATSAPP))
        assertFalse(StorageHelper.isValidStatusTreeDocumentId("primary:Pictures/StatusSaver", WhatsAppSource.WHATSAPP))
        assertFalse(StorageHelper.isValidStatusTreeDocumentId(null, WhatsAppSource.WHATSAPP))
    }
}
