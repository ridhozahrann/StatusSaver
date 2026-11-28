package com.statussaver.app.data

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.statussaver.app.R

enum class WhatsAppSource(
    @StringRes val labelRes: Int,
    val packageName: String,
    val prefKey: String,
    val android11DocumentId: String,
    val legacyDocumentId: String,
    val displayPathHint: String
) {
    WHATSAPP(
        labelRes = R.string.source_whatsapp,
        packageName = "com.whatsapp",
        prefKey = "tree_uri_whatsapp",
        android11DocumentId = "primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses",
        legacyDocumentId = "primary:WhatsApp/Media/.Statuses",
        displayPathHint = "Android > media > com.whatsapp > WhatsApp > Media > .Statuses"
    ),
    WHATSAPP_BUSINESS(
        labelRes = R.string.source_whatsapp_business,
        packageName = "com.whatsapp.w4b",
        prefKey = "tree_uri_whatsapp_business",
        android11DocumentId = "primary:Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses",
        legacyDocumentId = "primary:WhatsApp Business/Media/.Statuses",
        displayPathHint = "Android > media > com.whatsapp.w4b > WhatsApp Business > Media > .Statuses"
    )
}

@Immutable
data class StatusItem(
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val isVideo: Boolean,
    val lastModified: Long,
    val size: Long,
    val durationMs: Long? = null,
    val isSaved: Boolean = false,
    val isFromSavedGallery: Boolean = false
)
