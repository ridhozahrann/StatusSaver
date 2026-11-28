package com.statussaver.app.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.statussaver.app.utils.StorageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

sealed class SaveResult {
    data class Saved(val uri: Uri?, val alreadyExisted: Boolean) : SaveResult()
    data class Error(val message: String) : SaveResult()
}

class StatusRepository(private val context: Context) {

    private val durationCache = ConcurrentHashMap<Uri, Long>()

    suspend fun loadStatuses(source: WhatsAppSource): List<StatusItem> = withContext(Dispatchers.IO) {
        val treeUri = StorageHelper.getSavedTreeUri(context, source) ?: return@withContext emptyList()
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        if (!rootDoc.exists() || !rootDoc.canRead()) return@withContext emptyList()

        // If user selected parent Media folder instead of .Statuses directly, look inside .Statuses
        val targetDir = if (rootDoc.name == ".Statuses") {
            rootDoc
        } else {
            rootDoc.findFile(".Statuses")?.takeIf { it.isDirectory && it.canRead() } ?: rootDoc
        }

        val savedNames = StorageHelper.getSavedFileNames(context)
        val items = queryChildrenFast(treeUri, targetDir, savedNames)
            ?: listFilesFallback(targetDir, savedNames)

        items.sortedByDescending { it.lastModified }
    }

    private fun queryChildrenFast(
        treeUri: Uri,
        targetDir: DocumentFile,
        savedNames: Set<String>
    ): List<StatusItem>? {
        val documentId = runCatching { DocumentsContract.getDocumentId(targetDir.uri) }.getOrNull()
            ?: return null
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE
        )

        val result = ArrayList<StatusItem>()
        val cursor = runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)
        }.getOrNull() ?: return null

        cursor.use { c ->
            val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val modIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

            if (idIdx < 0 || nameIdx < 0) return null

            while (c.moveToNext()) {
                val docId = c.getString(idIdx) ?: continue
                val name = c.getString(nameIdx) ?: continue
                val rawMime = if (mimeIdx >= 0) c.getString(mimeIdx) else null
                if (rawMime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                if (!StorageHelper.isSupportedStatusFile(name)) continue

                val itemUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                val isVideo = StorageHelper.isVideoFile(name)
                val lastModified = if (modIdx >= 0 && !c.isNull(modIdx)) c.getLong(modIdx) else 0L
                val size = if (sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx) else 0L

                result.add(
                    StatusItem(
                        uri = itemUri,
                        name = name,
                        mimeType = StorageHelper.resolveMimeType(name, rawMime),
                        isVideo = isVideo,
                        lastModified = lastModified,
                        size = size,
                        durationMs = if (isVideo) durationCache[itemUri] else null,
                        isSaved = name in savedNames
                    )
                )
            }
        }
        return result
    }

    private fun listFilesFallback(
        targetDir: DocumentFile,
        savedNames: Set<String>
    ): List<StatusItem> {
        return targetDir.listFiles().mapNotNull { file ->
            if (!file.isFile) return@mapNotNull null
            val name = file.name ?: return@mapNotNull null
            if (!StorageHelper.isSupportedStatusFile(name)) return@mapNotNull null
            val isVideo = StorageHelper.isVideoFile(name)
            StatusItem(
                uri = file.uri,
                name = name,
                mimeType = StorageHelper.resolveMimeType(name, file.type),
                isVideo = isVideo,
                lastModified = file.lastModified(),
                size = file.length(),
                durationMs = if (isVideo) durationCache[file.uri] else null,
                isSaved = name in savedNames
            )
        }
    }

    suspend fun getVideoDuration(uri: Uri): Long? = withContext(Dispatchers.IO) {
        durationCache[uri]?.let { return@withContext it }
        val retriever = MediaMetadataRetriever()
        val duration = try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
        if (duration != null && duration > 0L) {
            durationCache[uri] = duration
        }
        duration
    }

    suspend fun saveStatus(item: StatusItem): SaveResult = withContext(Dispatchers.IO) {
        if (item.name in StorageHelper.getSavedFileNames(context)) {
            val existingUri = findExistingMediaUri(item)
            return@withContext SaveResult.Saved(existingUri, alreadyExisted = true)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveViaMediaStore(item)
        } else {
            saveViaLegacyExternalStorage(item)
        }
    }

    private fun saveViaMediaStore(item: StatusItem): SaveResult {
        val resolver = context.contentResolver
        val collection = if (item.isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val relativeDir = if (item.isVideo) {
            "${Environment.DIRECTORY_MOVIES}/${StorageHelper.STATUS_SAVER_DIR}"
        } else {
            "${Environment.DIRECTORY_PICTURES}/${StorageHelper.STATUS_SAVER_DIR}"
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, item.name)
            put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val destUri = resolver.insert(collection, values)
            ?: return SaveResult.Error("Gagal membuat file di MediaStore.")

        return try {
            val input = resolver.openInputStream(item.uri)
                ?: throw IOException("Tidak dapat membaca file sumber.")
            val output = resolver.openOutputStream(destUri)
                ?: throw IOException("Tidak dapat menulis ke galeri.")

            input.use { inStream ->
                output.use { outStream ->
                    inStream.copyTo(outStream, bufferSize = 16 * 1024)
                }
            }

            val finishValues = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(destUri, finishValues, null, null)
            SaveResult.Saved(destUri, alreadyExisted = false)
        } catch (e: Exception) {
            runCatching { resolver.delete(destUri, null, null) }
            SaveResult.Error(e.localizedMessage ?: "Gagal menyimpan status ke galeri.")
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun saveViaLegacyExternalStorage(item: StatusItem): SaveResult {
        val baseDirType = if (item.isVideo) {
            Environment.DIRECTORY_MOVIES
        } else {
            Environment.DIRECTORY_PICTURES
        }
        val targetDir = File(
            Environment.getExternalStoragePublicDirectory(baseDirType),
            StorageHelper.STATUS_SAVER_DIR
        )
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            return SaveResult.Error("Gagal membuat folder StatusSaver.")
        }

        val destFile = File(targetDir, item.name)
        return try {
            val input = context.contentResolver.openInputStream(item.uri)
                ?: throw IOException("Tidak dapat membaca file sumber.")
            input.use { inStream ->
                FileOutputStream(destFile).use { outStream ->
                    inStream.copyTo(outStream, bufferSize = 16 * 1024)
                }
            }

            val scannedUri = scanMediaFile(destFile, item.mimeType)
            SaveResult.Saved(scannedUri ?: Uri.fromFile(destFile), alreadyExisted = false)
        } catch (e: Exception) {
            if (destFile.exists()) {
                runCatching { destFile.delete() }
            }
            SaveResult.Error(e.localizedMessage ?: "Gagal menyimpan status ke galeri.")
        }
    }

    private suspend fun scanMediaFile(file: File, mimeType: String): Uri? =
        suspendCancellableCoroutine { continuation ->
            MediaScannerConnection.scanFile(
                context,
                arrayOf(file.absolutePath),
                arrayOf(mimeType)
            ) { _, uri ->
                if (continuation.isActive) {
                    continuation.resume(uri)
                }
            }
        }

    private fun findExistingMediaUri(item: StatusItem): Uri? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (item.isVideo) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val projection = arrayOf(MediaStore.MediaColumns._ID)
            val selection =
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
            val args = arrayOf(item.name, "%${StorageHelper.STATUS_SAVER_DIR}%")
            context.contentResolver.query(collection, projection, selection, args, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val id = cursor.getLong(0)
                        return Uri.withAppendedPath(collection, id.toString())
                    }
                }
            return null
        } else {
            @Suppress("DEPRECATION")
            val baseDir = Environment.getExternalStoragePublicDirectory(
                if (item.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
            )
            val file = File(File(baseDir, StorageHelper.STATUS_SAVER_DIR), item.name)
            return if (file.exists()) Uri.fromFile(file) else null
        }
    }
}
