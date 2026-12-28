package com.litesearch.app.download

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED
}

data class DownloadTask(
    val id: String = UUID.randomUUID().toString().replace("-", ""),
    val url: String,
    val finalUrl: String = url,
    val fileName: String,
    val fileNameHint: String? = null,
    val mimeType: String = "application/octet-stream",
    val referer: String? = null,
    val userAgent: String? = null,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val error: String? = null,
    val savedUri: String? = null,
    val savedPath: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val isActive: Boolean
        get() = status == DownloadStatus.QUEUED || status == DownloadStatus.DOWNLOADING

    val progressFraction: Float?
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }
}

/**
 * In-memory + SharedPreferences-backed store for download tasks.
 * The actual in-flight byte state lives in the downloader's .part/.meta files;
 * only task metadata is persisted here.
 */
object DownloadStore {
    private const val PREFS_NAME = "litesearch_downloads"
    private const val KEY_TASKS = "tasks_v1"
    private const val MAX_TASKS = 80

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val ctx = context.applicationContext
            appContext = ctx
            _tasks.value = load(ctx)
            initialized = true
        }
    }

    fun find(id: String): DownloadTask? = _tasks.value.firstOrNull { it.id == id }

    fun add(task: DownloadTask) {
        _tasks.update { current ->
            val merged = listOf(task) + current.filterNot { it.id == task.id }
            prune(merged)
        }
        persist()
    }

    fun update(id: String, persistNow: Boolean = true, transform: (DownloadTask) -> DownloadTask) {
        var changed = false
        _tasks.update { current ->
            val next = current.map { task ->
                if (task.id == id) {
                    val updated = transform(task)
                    if (updated != task) changed = true
                    updated
                } else {
                    task
                }
            }
            next
        }
        if (changed && persistNow) persist()
    }

    fun remove(id: String) {
        _tasks.update { current -> current.filterNot { it.id == id } }
        persist()
    }

    fun persist() {
        val ctx = appContext ?: return
        val array = JSONArray()
        _tasks.value.forEach { task ->
            array.put(JSONObject().apply {
                put("id", task.id)
                put("url", task.url)
                put("finalUrl", task.finalUrl)
                put("fileName", task.fileName)
                task.fileNameHint?.let { put("fileNameHint", it) }
                put("mimeType", task.mimeType)
                task.referer?.let { put("referer", it) }
                task.userAgent?.let { put("userAgent", it) }
                put("status", task.status.name)
                put("downloadedBytes", task.downloadedBytes)
                put("totalBytes", task.totalBytes)
                task.error?.let { put("error", it) }
                task.savedUri?.let { put("savedUri", it) }
                task.savedPath?.let { put("savedPath", it) }
                put("createdAt", task.createdAt)
            })
        }
        runCatching {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_TASKS, array.toString())
                .apply()
        }
    }

    private fun prune(tasks: List<DownloadTask>): List<DownloadTask> {
        if (tasks.size <= MAX_TASKS) return tasks
        val keep = mutableListOf<DownloadTask>()
        var droppedFinished = 0
        val finishedToDrop = tasks.size - MAX_TASKS
        for (task in tasks) {
            if (task.isActive || task.status == DownloadStatus.PAUSED) {
                keep.add(task)
            } else if (droppedFinished < finishedToDrop) {
                droppedFinished++
            } else {
                keep.add(task)
            }
        }
        return keep
    }

    private fun load(context: Context): List<DownloadTask> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TASKS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val url = obj.optString("url").trim()
                    if (url.isEmpty()) continue
                    val storedStatus = runCatching {
                        DownloadStatus.valueOf(obj.optString("status"))
                    }.getOrDefault(DownloadStatus.PAUSED)
                    // A process that died mid-download can always be resumed from its .part/.meta files.
                    val status = if (storedStatus == DownloadStatus.QUEUED || storedStatus == DownloadStatus.DOWNLOADING) {
                        DownloadStatus.PAUSED
                    } else {
                        storedStatus
                    }
                    add(
                        DownloadTask(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString().replace("-", "") },
                            url = url,
                            finalUrl = obj.optString("finalUrl").ifBlank { url },
                            fileName = obj.optString("fileName").ifBlank { DownloadUtils.chooseFileName(null, null, url, null) },
                            fileNameHint = obj.optString("fileNameHint").takeIf { it.isNotBlank() },
                            mimeType = obj.optString("mimeType").ifBlank { "application/octet-stream" },
                            referer = obj.optString("referer").takeIf { it.isNotBlank() },
                            userAgent = obj.optString("userAgent").takeIf { it.isNotBlank() },
                            status = status,
                            downloadedBytes = obj.optLong("downloadedBytes", 0L).coerceAtLeast(0L),
                            totalBytes = obj.optLong("totalBytes", -1L),
                            speedBytesPerSec = 0L,
                            error = obj.optString("error").takeIf { it.isNotBlank() },
                            savedUri = obj.optString("savedUri").takeIf { it.isNotBlank() },
                            savedPath = obj.optString("savedPath").takeIf { it.isNotBlank() },
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
