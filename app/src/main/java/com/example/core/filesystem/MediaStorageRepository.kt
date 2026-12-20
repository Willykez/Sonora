package com.example.core.filesystem

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

sealed interface StorageResult<out T> {
    data class Success<T>(val data: T) : StorageResult<T>
    data class PermissionRequired(val message: String) : StorageResult<Nothing>
    data class InsufficientSpace(val message: String) : StorageResult<Nothing>
    data class NameConflict(val existingName: String) : StorageResult<Nothing>
    data class NotFound(val target: String) : StorageResult<Nothing>
    data class Error(val message: String, val cause: Throwable? = null) : StorageResult<Nothing>
}

data class StorageEntry(
    val uri: Uri,
    val name: String,
    val isDirectory: Boolean,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val extension: String
)

data class StorageProperties(
    val name: String,
    val uriString: String,
    val mimeType: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val itemCount: Int,
    val lastModifiedMs: Long
)

/**
 * Unified local storage adapter over Storage Access Framework (DocumentFile) and app-owned files.
 * Never assumes raw filesystem paths or MANAGE_EXTERNAL_STORAGE.
 */
class MediaStorageRepository(private val context: Context) {

    suspend fun listFiles(directoryUri: Uri): StorageResult<List<StorageEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = DocumentFile.fromTreeUri(context, directoryUri)
                ?: DocumentFile.fromSingleUri(context, directoryUri)
                ?: return@withContext StorageResult.NotFound(directoryUri.toString())

            if (!dir.canRead()) {
                return@withContext StorageResult.PermissionRequired("SAF read permission revoked or unavailable.")
            }

            val entries = dir.listFiles().map { file ->
                val name = file.name.orEmpty().ifBlank { "Unnamed" }
                StorageEntry(
                    uri = file.uri,
                    name = name,
                    isDirectory = file.isDirectory,
                    mimeType = file.type.orEmpty().ifBlank { if (file.isDirectory) "vnd.android.document/directory" else "application/octet-stream" },
                    sizeBytes = if (file.isFile) file.length().coerceAtLeast(0L) else 0L,
                    lastModifiedMs = file.lastModified(),
                    extension = if (file.isFile) name.substringAfterLast('.', "").lowercase() else ""
                )
            }
            StorageResult.Success(entries)
        }.getOrElse { err ->
            when (err) {
                is SecurityException -> StorageResult.PermissionRequired("Storage access was revoked for this directory.")
                else -> StorageResult.Error(err.localizedMessage ?: "Failed to list directory.", err)
            }
        }
    }

    suspend fun createDirectory(parentUri: Uri, name: String): StorageResult<Uri> = withContext(Dispatchers.IO) {
        val cleanName = sanitizeFileName(name)
        if (cleanName.isBlank()) return@withContext StorageResult.Error("Invalid folder name.")
        runCatching {
            val parent = DocumentFile.fromTreeUri(context, parentUri)
                ?: return@withContext StorageResult.NotFound(parentUri.toString())
            if (!parent.canWrite()) return@withContext StorageResult.PermissionRequired("Write permission required.")
            if (parent.findFile(cleanName) != null) return@withContext StorageResult.NameConflict(cleanName)
            val created = parent.createDirectory(cleanName)
                ?: return@withContext StorageResult.Error("Could not create folder '$cleanName'.")
            StorageResult.Success(created.uri)
        }.getOrElse { err ->
            StorageResult.Error(err.localizedMessage ?: "Failed to create folder.", err)
        }
    }

    suspend fun rename(targetUri: Uri, newName: String): StorageResult<Uri> = withContext(Dispatchers.IO) {
        val cleanName = sanitizeFileName(newName)
        if (cleanName.isBlank()) return@withContext StorageResult.Error("Invalid name.")
        runCatching {
            val renamed = DocumentsContract.renameDocument(context.contentResolver, targetUri, cleanName)
            if (renamed != null) {
                StorageResult.Success(renamed)
            } else {
                val doc = DocumentFile.fromSingleUri(context, targetUri)
                if (doc?.renameTo(cleanName) == true) StorageResult.Success(doc.uri)
                else StorageResult.Error("Rename failed — file may be read-only.")
            }
        }.getOrElse { err ->
            when (err) {
                is SecurityException -> StorageResult.PermissionRequired("Write access required to rename.")
                else -> StorageResult.Error(err.localizedMessage ?: "Rename error.", err)
            }
        }
    }

    suspend fun copy(sourceUri: Uri, destDirUri: Uri, targetName: String): StorageResult<Uri> = withContext(Dispatchers.IO) {
        val cleanName = sanitizeFileName(targetName)
        if (cleanName.isBlank()) return@withContext StorageResult.Error("Invalid destination filename.")
        runCatching {
            val destDir = DocumentFile.fromTreeUri(context, destDirUri)
                ?: return@withContext StorageResult.NotFound(destDirUri.toString())
            if (!destDir.canWrite()) return@withContext StorageResult.PermissionRequired("Write access required.")
            if (destDir.findFile(cleanName) != null) return@withContext StorageResult.NameConflict(cleanName)

            val mime = context.contentResolver.getType(sourceUri) ?: "application/octet-stream"
            val targetDoc = destDir.createFile(mime, cleanName)
                ?: return@withContext StorageResult.Error("Unable to create destination file.")

            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                context.contentResolver.openOutputStream(targetDoc.uri)?.use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                } ?: return@withContext StorageResult.Error("Unable to open output stream.")
            } ?: return@withContext StorageResult.NotFound(sourceUri.toString())

            StorageResult.Success(targetDoc.uri)
        }.getOrElse { err ->
            when (err) {
                is IOException -> if (err.message?.contains("ENOSPC", true) == true) {
                    StorageResult.InsufficientSpace("Not enough storage space.")
                } else StorageResult.Error(err.localizedMessage ?: "Copy failed.", err)
                is SecurityException -> StorageResult.PermissionRequired("Permission revoked during copy.")
                else -> StorageResult.Error(err.localizedMessage ?: "Copy failed.", err)
            }
        }
    }

    suspend fun move(sourceUri: Uri, destDirUri: Uri, targetName: String): StorageResult<Uri> = withContext(Dispatchers.IO) {
        when (val copied = copy(sourceUri, destDirUri, targetName)) {
            is StorageResult.Success -> {
                val deleted = delete(sourceUri)
                if (deleted is StorageResult.Success) copied
                else StorageResult.Error("Copied to destination, but could not remove original.")
            }
            else -> copied
        }
    }

    suspend fun delete(targetUri: Uri): StorageResult<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val doc = DocumentFile.fromSingleUri(context, targetUri)
                ?: DocumentFile.fromTreeUri(context, targetUri)
                ?: return@withContext StorageResult.NotFound(targetUri.toString())
            if (!doc.canWrite()) {
                return@withContext StorageResult.PermissionRequired("User confirmation or write grant required to delete.")
            }
            val ok = doc.delete()
            if (ok) StorageResult.Success(true) else StorageResult.Error("Could not delete item.")
        }.getOrElse { err ->
            when (err) {
                is SecurityException -> StorageResult.PermissionRequired("Permission required to delete this file.")
                else -> StorageResult.Error(err.localizedMessage ?: "Delete failed.", err)
            }
        }
    }

    suspend fun getProperties(uri: Uri): StorageResult<StorageProperties> = withContext(Dispatchers.IO) {
        runCatching {
            val doc = DocumentFile.fromTreeUri(context, uri)
                ?: DocumentFile.fromSingleUri(context, uri)
                ?: return@withContext StorageResult.NotFound(uri.toString())
            val isDir = doc.isDirectory
            val (size, count) = if (isDir) computeDirStats(doc, depth = 0) else (doc.length().coerceAtLeast(0L) to 1)
            StorageResult.Success(
                StorageProperties(
                    name = doc.name.orEmpty().ifBlank { "Item" },
                    uriString = uri.toString(),
                    mimeType = doc.type.orEmpty().ifBlank { if (isDir) "Directory" else "Unknown" },
                    isDirectory = isDir,
                    sizeBytes = size,
                    itemCount = count,
                    lastModifiedMs = doc.lastModified()
                )
            )
        }.getOrElse { err ->
            StorageResult.Error(err.localizedMessage ?: "Unable to read properties.", err)
        }
    }

    private fun computeDirStats(dir: DocumentFile, depth: Int): Pair<Long, Int> {
        if (depth > 3) return 0L to 0
        var totalSize = 0L
        var totalCount = 0
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return 0L to 0
        for (child in children) {
            if (child.isDirectory) {
                val (s, c) = computeDirStats(child, depth + 1)
                totalSize += s
                totalCount += c
            } else {
                totalSize += child.length().coerceAtLeast(0L)
                totalCount += 1
            }
        }
        return totalSize to totalCount
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.trim()
            .replace(Regex("""[/\\:*?"<>|]"""), "_")
            .take(120)
    }
}
