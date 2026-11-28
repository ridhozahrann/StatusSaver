package com.statussaver.app.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.statussaver.app.data.StatusItem
import com.statussaver.app.data.WhatsAppSource
import com.statussaver.app.ui.StatusStateLogic
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale

object StorageHelper {

    const val STATUS_SAVER_DIR = "StatusSaver"
    private const val PREFS_NAME = "status_saver_prefs"
    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")
    private val VIDEO_EXTENSIONS = setOf("mp4")

    fun getInitialDocumentId(
        source: WhatsAppSource,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): String {
        return if (sdkInt >= Build.VERSION_CODES.R) {
            source.android11DocumentId
        } else {
            source.legacyDocumentId
        }
    }

    fun buildInitialStatusesUri(source: WhatsAppSource): Uri {
        return DocumentsContract.buildDocumentUri(
            EXTERNAL_STORAGE_AUTHORITY,
            getInitialDocumentId(source)
        )
    }

    fun isValidStatusTreeDocumentId(
        documentId: String?,
        source: WhatsAppSource
    ): Boolean {
        if (documentId.isNullOrBlank()) return false
        val normalized = documentId.trim().trimEnd('/').lowercase(Locale.ROOT)
        if (normalized.isEmpty() || normalized.endsWith(":")) return false

        val isExpectedFolder = normalized.endsWith("/.statuses") ||
            normalized.endsWith(":.statuses") ||
            normalized.endsWith("/media")
        if (!isExpectedFolder) return false

        return when (source) {
            WhatsAppSource.WHATSAPP -> {
                !normalized.contains("com.whatsapp.w4b") &&
                    !normalized.contains("whatsapp business") &&
                    (normalized.contains("com.whatsapp") || normalized.contains("whatsapp"))
            }
            WhatsAppSource.WHATSAPP_BUSINESS -> {
                normalized.contains("com.whatsapp.w4b") || normalized.contains("whatsapp business")
            }
        }
    }

    fun saveTreeUri(context: Context, source: WhatsAppSource, uri: Uri) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(source.prefKey, uri.toString())
            .apply()
    }

    fun getSavedTreeUri(context: Context, source: WhatsAppSource): Uri? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(source.prefKey, null)
        return raw?.let(Uri::parse)
    }

    fun releasePersistedReadPermissionIfUnused(
        context: Context,
        oldUri: Uri?,
        sourceBeingReplaced: WhatsAppSource
    ) {
        if (oldUri == null) return
        val usedByOtherSource = WhatsAppSource.entries.any { other ->
            other != sourceBeingReplaced && getSavedTreeUri(context, other) == oldUri
        }
        if (!usedByOtherSource) {
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    oldUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
    }

    fun hasPersistedReadPermission(context: Context, source: WhatsAppSource): Boolean {
        val savedUri = getSavedTreeUri(context, source) ?: return false
        val hasPersisted = context.contentResolver.persistedUriPermissions.any { permission ->
            permission.uri == savedUri && permission.isReadPermission
        }
        if (!hasPersisted) return false
        val rootDoc = DocumentFile.fromTreeUri(context, savedUri)
        return rootDoc != null && rootDoc.exists() && rootDoc.canRead()
    }

    fun hasAnyPersistedPermission(context: Context): Boolean {
        return WhatsAppSource.entries.any { hasPersistedReadPermission(context, it) }
    }

    fun isSupportedStatusFile(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        if (name.startsWith(".")) return false
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return ext in IMAGE_EXTENSIONS || ext in VIDEO_EXTENSIONS
    }

    fun isVideoFile(name: String): Boolean {
        return name.substringAfterLast('.', "").lowercase(Locale.ROOT) in VIDEO_EXTENSIONS
    }

    fun resolveMimeType(name: String, rawMimeType: String? = null): String {
        if (!rawMimeType.isNullOrBlank() && rawMimeType != "application/octet-stream") {
            return rawMimeType
        }
        return when (name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "mp4" -> "video/mp4"
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }
    }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / kb)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", bytes / mb)
            else -> String.format(Locale.US, "%.2f GB", bytes / gb)
        }
    }

    fun formatTimestamp(timestampMs: Long): String {
        if (timestampMs <= 0L) return "-"
        return DateFormat.getDateTimeInstance(
            DateFormat.MEDIUM,
            DateFormat.SHORT,
            Locale.getDefault()
        ).format(Date(timestampMs))
    }

    fun getAppVersionName(context: Context): String {
        return runCatching {
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            packageInfo.versionName ?: "1.2.0"
        }.getOrDefault("1.2.0")
    }

    fun getSavedFileNames(context: Context): Set<String> {
        val names = HashSet<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val projection = arrayOf(MediaStore.MediaColumns.DISPLAY_NAME)
            val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
            val args = arrayOf("%$STATUS_SAVER_DIR%")
            val uris = listOf(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            )
            for (collection in uris) {
                context.contentResolver.query(collection, projection, selection, args, null)
                    ?.use { cursor ->
                        val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            while (cursor.moveToNext()) {
                                cursor.getString(nameIdx)?.let { names.add(it) }
                            }
                        }
                    }
            }
        } else {
            @Suppress("DEPRECATION")
            val dirs = listOf(
                File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    STATUS_SAVER_DIR
                ),
                File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                    STATUS_SAVER_DIR
                )
            )
            for (dir in dirs) {
                dir.listFiles()?.forEach { file ->
                    if (file.isFile) {
                        names.add(file.name)
                    }
                }
            }
        }
        return names
    }

    fun openInGallery(context: Context, savedUri: Uri?, isVideo: Boolean) {
        val mime = if (isVideo) "video/*" else "image/*"
        if (savedUri != null && savedUri.scheme == "content") {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(savedUri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (launchSafely(context, viewIntent)) return
        }

        val galleryMain = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_GALLERY)
        }
        if (launchSafely(context, galleryMain)) return

        val fallbackCollection = if (isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(fallbackCollection, mime)
        }
        launchSafely(context, fallbackIntent)
    }

    fun shareStatus(context: Context, item: StatusItem, chooserTitle: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = item.mimeType
            putExtra(Intent.EXTRA_STREAM, item.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        launchSafely(context, chooser)
    }

    fun openDirectWhatsAppChat(
        context: Context,
        normalizedPhone: String,
        message: String,
        targetSource: WhatsAppSource
    ): Boolean {
        val url = StatusStateLogic.buildWhatsAppChatUrl(normalizedPhone, message)
        val uri = Uri.parse(url)
        val targetedIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage(targetSource.packageName)
        }
        if (launchSafely(context, targetedIntent)) {
            return true
        }
        val fallbackIntent = Intent(Intent.ACTION_VIEW, uri)
        return launchSafely(context, fallbackIntent)
    }

    private fun launchSafely(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
