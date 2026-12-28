package com.litesearch.app.download

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.io.OutputStream

data class SavedDownload(
    val fileName: String,
    val uri: String?,
    val path: String?
)

enum class OpenFileResult {
    OPENED,
    NEED_INSTALL_PERMISSION,
    FAILED
}

object DownloadSaver {

    fun saveToDownloads(context: Context, source: File, desiredName: String, mimeType: String): SavedDownload {
        val saved = save(context, desiredName, mimeType) { output ->
            source.inputStream().use { input -> input.copyTo(output, 64 * 1024) }
        }
        runCatching { source.delete() }
        return saved
    }

    fun saveBytesToDownloads(context: Context, bytes: ByteArray, desiredName: String, mimeType: String): SavedDownload {
        return save(context, desiredName, mimeType) { output -> output.write(bytes) }
    }

    private fun save(
        context: Context,
        desiredName: String,
        mimeType: String,
        write: (OutputStream) -> Unit
    ): SavedDownload {
        val safeMime = mimeType.ifBlank { "application/octet-stream" }
        val safeName = DownloadUtils.sanitizeFileName(desiredName) ?: "download"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveViaMediaStore(context, safeName, safeMime, write)
        } else {
            saveLegacy(context, safeName, safeMime, write)
        }
    }

    private fun saveViaMediaStore(
        context: Context,
        desiredName: String,
        mimeType: String,
        write: (OutputStream) -> Unit
    ): SavedDownload {
        val resolver = context.contentResolver
        val uniqueName = DownloadUtils.uniqueDownloadName(desiredName) { candidate ->
            mediaStoreNameExists(context, candidate)
        }
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, uniqueName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("无法创建下载文件")
        try {
            val output = resolver.openOutputStream(uri) ?: throw IOException("无法写入下载文件")
            output.use(write)
            val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw IOException(e.message ?: "保存下载文件失败", e)
        }
        return SavedDownload(uniqueName, uri.toString(), null)
    }

    private fun mediaStoreNameExists(context: Context, name: String): Boolean {
        return runCatching {
            context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Downloads._ID),
                "${MediaStore.Downloads.DISPLAY_NAME} = ?",
                arrayOf(name),
                null
            )?.use { it.moveToFirst() } ?: false
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun saveLegacy(
        context: Context,
        desiredName: String,
        mimeType: String,
        write: (OutputStream) -> Unit
    ): SavedDownload {
        val hasPublicPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
        val dir = if (hasPublicPermission) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        } else {
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: File(context.filesDir, "downloads")
        }
        if (!dir.exists()) dir.mkdirs()
        val uniqueName = DownloadUtils.uniqueDownloadName(desiredName) { candidate ->
            File(dir, candidate).exists()
        }
        val dest = File(dir, uniqueName)
        try {
            dest.outputStream().use(write)
        } catch (e: Exception) {
            runCatching { dest.delete() }
            throw IOException(e.message ?: "保存下载文件失败", e)
        }
        if (hasPublicPermission) {
            runCatching {
                MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf(mimeType), null)
            }
        }
        return SavedDownload(uniqueName, null, dest.absolutePath)
    }
}

object DownloadFiles {

    fun tempDir(context: Context): File {
        val base = context.getExternalFilesDir("downloads") ?: File(context.filesDir, "downloads")
        return File(base, "tmp").apply { if (!exists()) mkdirs() }
    }

    fun deleteTemporary(context: Context, taskId: String) {
        val dir = tempDir(context)
        runCatching { File(dir, "$taskId.part").delete() }
        runCatching { File(dir, "$taskId.meta").delete() }
    }

    fun savedFileUri(context: Context, task: DownloadTask): Uri? {
        task.savedUri?.takeIf { it.isNotBlank() }?.let { return Uri.parse(it) }
        val path = task.savedPath?.takeIf { it.isNotBlank() } ?: return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }

    fun isApk(task: DownloadTask): Boolean {
        return task.fileName.endsWith(".apk", ignoreCase = true) ||
            task.mimeType.equals("application/vnd.android.package-archive", ignoreCase = true)
    }

    fun openSavedFile(context: Context, task: DownloadTask): OpenFileResult {
        val uri = savedFileUri(context, task) ?: return OpenFileResult.FAILED
        val apk = isApk(task)
        if (apk && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(settingsIntent) }
            return OpenFileResult.NEED_INSTALL_PERMISSION
        }
        val mime = if (apk) "application/vnd.android.package-archive" else {
            task.mimeType.ifBlank { "application/octet-stream" }
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            OpenFileResult.OPENED
        }.getOrDefault(OpenFileResult.FAILED)
    }

    fun deleteSavedFile(context: Context, task: DownloadTask) {
        task.savedUri?.takeIf { it.isNotBlank() }?.let { uriString ->
            runCatching { context.contentResolver.delete(Uri.parse(uriString), null, null) }
        }
        task.savedPath?.takeIf { it.isNotBlank() }?.let { path ->
            runCatching { File(path).delete() }
        }
        deleteTemporary(context, task.id)
    }
}
