package com.statussaver.app.data

import android.net.Uri

enum class WhatsAppSource(
    val label: String,
    val packageName: String,
    val prefKey: String,
    val android11DocumentId: String,
    val legacyDocumentId: String,
    val displayPathHint: String
) {
    WHATSAPP(
        label = "WhatsApp",
        packageName = "com.whatsapp",
        prefKey = "tree_uri_whatsapp",
        android11DocumentId = "primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses",
        legacyDocumentId = "primary:WhatsApp/Media/.Statuses",
        displayPathHint = "Android > media > com.whatsapp > WhatsApp > Media > .Statuses"
    ),
    WHATSAPP_BUSINESS(
        label = "WA Business",
        packageName = "com.whatsapp.w4b",
        prefKey = "tree_uri_whatsapp_business",
        android11DocumentId = "primary:Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses",
        legacyDocumentId = "primary:WhatsApp Business/Media/.Statuses",
        displayPathHint = "Android > media > com.whatsapp.w4b > WhatsApp Business > Media > .Statuses"
    )
}

data class StatusItem(
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val isVideo: Boolean,
    val lastModified: Long,
    val size: Long,
    val durationMs: Long? = null,
    val isSaved: Boolean = false
)
