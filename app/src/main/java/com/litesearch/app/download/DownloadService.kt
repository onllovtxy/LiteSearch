package com.litesearch.app.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.litesearch.app.MainActivity
import com.litesearch.app.R
import com.litesearch.app.browser.BrowserUtils
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class DownloadService : Service() {

    private data class ActiveDownload(
        val task: DownloadTask,
        val engine: MultiThreadDownloader
    )

    companion object {
        private const val ACTION_START = "com.litesearch.app.download.action.START"
        private const val ACTION_PAUSE = "com.litesearch.app.download.action.PAUSE"
        private const val ACTION_RESUME = "com.litesearch.app.download.action.RESUME"
        private const val ACTION_CANCEL = "com.litesearch.app.download.action.CANCEL"
        private const val ACTION_DELETE = "com.litesearch.app.download.action.DELETE"

        private const val EXTRA_TASK_ID = "task_id"
        private const val EXTRA_URL = "url"
        private const val EXTRA_FILE_NAME = "file_name"
        private const val EXTRA_MIME_TYPE = "mime_type"
        private const val EXTRA_REFERER = "referer"
        private const val EXTRA_USER_AGENT = "user_agent"

        private const val CHANNEL_ID = "litesearch_downloads"
        private const val SUMMARY_NOTIFICATION_ID = 0x4C535501
        private const val MAX_THREADS = 6
        private const val PERSIST_INTERVAL_MS = 2_500L
        private const val SUMMARY_INTERVAL_MS = 900L

        fun enqueue(
            context: Context,
            url: String,
            fileNameHint: String?,
            mimeType: String?,
            referer: String?,
            userAgent: String?
        ) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_FILE_NAME, fileNameHint)
                putExtra(EXTRA_MIME_TYPE, mimeType)
                putExtra(EXTRA_REFERER, referer)
                putExtra(EXTRA_USER_AGENT, userAgent)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun resume(context: Context, taskId: String) = startFromUi(context, ACTION_RESUME, taskId)

        fun pause(context: Context, taskId: String) = startFromUi(context, ACTION_PAUSE, taskId)

        fun cancel(context: Context, taskId: String) = startFromUi(context, ACTION_CANCEL, taskId)

        fun delete(context: Context, taskId: String) = startFromUi(context, ACTION_DELETE, taskId)

        private fun startFromUi(context: Context, action: String, taskId: String) {
            val intent = Intent(context, DownloadService::class.java).apply {
                this.action = action
                putExtra(EXTRA_TASK_ID, taskId)
            }
            runCatching {
                if (action == ACTION_RESUME) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            }
        }
    }

    private val active = ConcurrentHashMap<String, ActiveDownload>()
    private lateinit var notificationManager: NotificationManager
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastSummaryUpdateMs = 0L
    private var lastProgressPersistMs = 0L

    override fun onCreate() {
        super.onCreate()
        DownloadStore.init(applicationContext)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        DownloadStore.init(applicationContext)
        val action = intent?.action
        if (action == ACTION_START || action == ACTION_RESUME) {
            // Guarantee startForeground() is called promptly for startForegroundService() intents.
            ensureForeground()
        }
        when (action) {
            ACTION_START -> handleStart(intent)
            ACTION_PAUSE -> intent.getStringExtra(EXTRA_TASK_ID)?.let { handlePause(it) }
            ACTION_RESUME -> intent.getStringExtra(EXTRA_TASK_ID)?.let { handleResume(it) }
            ACTION_CANCEL, ACTION_DELETE -> intent.getStringExtra(EXTRA_TASK_ID)?.let { handleDelete(it) }
        }
        if (active.isEmpty()) stopIfIdle()
        return START_NOT_STICKY
    }

    private fun handleStart(intent: Intent) {
        val url = intent.getStringExtra(EXTRA_URL)?.trim().orEmpty()
        if (url.isEmpty() || !BrowserUtils.isHttpOrHttps(url)) return
        val hint = intent.getStringExtra(EXTRA_FILE_NAME)?.takeIf { it.isNotBlank() }
        val mimeHint = intent.getStringExtra(EXTRA_MIME_TYPE)?.takeIf { it.isNotBlank() }
        val referer = intent.getStringExtra(EXTRA_REFERER)?.takeIf { it.isNotBlank() }
        val userAgent = intent.getStringExtra(EXTRA_USER_AGENT)?.takeIf { it.isNotBlank() }
        val task = DownloadTask(
            url = url,
            fileName = hint ?: DownloadUtils.chooseFileName(null, null, url, mimeHint),
            fileNameHint = hint,
            mimeType = mimeHint ?: "application/octet-stream",
            referer = referer,
            userAgent = userAgent,
            status = DownloadStatus.QUEUED
        )
        DownloadStore.add(task)
        startTask(task)
    }

    private fun handlePause(taskId: String) {
        active[taskId]?.engine?.pause()
    }

    private fun handleResume(taskId: String) {
        if (active.containsKey(taskId)) return
        val task = DownloadStore.find(taskId) ?: return
        if (task.status == DownloadStatus.COMPLETED) return
        startTask(task)
    }

    private fun handleDelete(taskId: String) {
        val entry = active.remove(taskId)
        entry?.engine?.cancel()
        val task = DownloadStore.find(taskId)
        if (task != null) {
            DownloadFiles.deleteSavedFile(this, task)
            DownloadStore.remove(taskId)
        } else {
            DownloadFiles.deleteTemporary(this, taskId)
        }
        notificationManager.cancel(taskNotificationId(taskId))
        refreshSummaryOrStop()
    }

    private fun startTask(task: DownloadTask) {
        if (active.containsKey(task.id)) return
        DownloadStore.update(task.id) {
            it.copy(status = DownloadStatus.DOWNLOADING, speedBytesPerSec = 0L, error = null)
        }
        notificationManager.notify(SUMMARY_NOTIFICATION_ID, buildSummaryNotification())

        var engineRef: MultiThreadDownloader? = null
        val engine = MultiThreadDownloader(
            context = applicationContext,
            taskId = task.id,
            url = task.url,
            suggestedFileName = task.fileNameHint,
            suggestedMimeType = task.mimeType.takeIf { it.isNotBlank() && it != "application/octet-stream" },
            referer = task.referer,
            userAgent = task.userAgent,
            maxThreads = MAX_THREADS,
            listener = object : MultiThreadDownloader.Listener {
                override fun onPrepared(fileName: String, mimeType: String, totalBytes: Long, finalUrl: String) {
                    if (DownloadStore.find(task.id) == null) return
                    DownloadStore.update(task.id) {
                        it.copy(
                            fileName = fileName,
                            mimeType = mimeType,
                            totalBytes = if (totalBytes > 0L) totalBytes else it.totalBytes,
                            finalUrl = finalUrl,
                            error = null
                        )
                    }
                    DownloadStore.find(task.id)?.let { updateTaskNotification(it) }
                }

                override fun onProgress(downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long) {
                    val current = DownloadStore.find(task.id) ?: return
                    if (current.status != DownloadStatus.DOWNLOADING) return
                    DownloadStore.update(task.id, persistNow = false) {
                        it.copy(
                            downloadedBytes = downloadedBytes,
                            totalBytes = if (totalBytes > 0L) totalBytes else it.totalBytes,
                            speedBytesPerSec = speedBytesPerSec
                        )
                    }
                    DownloadStore.find(task.id)?.let { updateTaskNotification(it) }
                    val now = System.currentTimeMillis()
                    if (now - lastSummaryUpdateMs >= SUMMARY_INTERVAL_MS) {
                        lastSummaryUpdateMs = now
                        notificationManager.notify(SUMMARY_NOTIFICATION_ID, buildSummaryNotification())
                    }
                    if (now - lastProgressPersistMs >= PERSIST_INTERVAL_MS) {
                        lastProgressPersistMs = now
                        DownloadStore.persist()
                    }
                }

                override fun onPaused(downloadedBytes: Long, totalBytes: Long) {
                    if (active[task.id]?.engine !== engineRef) return
                    active.remove(task.id)
                    DownloadStore.update(task.id) {
                        it.copy(
                            status = DownloadStatus.PAUSED,
                            downloadedBytes = if (downloadedBytes > 0L) downloadedBytes else it.downloadedBytes,
                            totalBytes = if (totalBytes > 0L) totalBytes else it.totalBytes,
                            speedBytesPerSec = 0L
                        )
                    }
                    notificationManager.cancel(taskNotificationId(task.id))
                    refreshSummaryOrStop()
                }

                override fun onCompleted(fileName: String, savedUri: String?, savedPath: String?) {
                    if (active[task.id]?.engine !== engineRef) return
                    active.remove(task.id)
                    val existing = DownloadStore.find(task.id) ?: return
                    val completed = existing.copy(
                        status = DownloadStatus.COMPLETED,
                        fileName = fileName,
                        downloadedBytes = if (existing.totalBytes > 0L) existing.totalBytes else existing.downloadedBytes,
                        speedBytesPerSec = 0L,
                        error = null,
                        savedUri = savedUri,
                        savedPath = savedPath
                    )
                    DownloadStore.update(task.id) { completed }
                    showCompletedNotification(completed)
                    refreshSummaryOrStop()
                }

                override fun onFailed(message: String) {
                    if (active[task.id]?.engine !== engineRef) return
                    active.remove(task.id)
                    val existing = DownloadStore.find(task.id) ?: return
                    val failed = existing.copy(
                        status = DownloadStatus.FAILED,
                        error = message,
                        speedBytesPerSec = 0L
                    )
                    DownloadStore.update(task.id) { failed }
                    showFailedNotification(failed)
                    refreshSummaryOrStop()
                }
            }
        )
        engineRef = engine
        active[task.id] = ActiveDownload(task, engine)
        engine.start()
    }

    private fun refreshSummaryOrStop() {
        if (active.isEmpty()) {
            stopIfIdle()
        } else {
            lastSummaryUpdateMs = System.currentTimeMillis()
            notificationManager.notify(SUMMARY_NOTIFICATION_ID, buildSummaryNotification())
        }
    }

    private fun ensureForeground() {
        val notification = buildSummaryNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(SUMMARY_NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(SUMMARY_NOTIFICATION_ID, notification)
        }
        acquireWakeLock()
    }

    private fun stopIfIdle() {
        if (active.isNotEmpty()) return
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireWakeLock() {
        if (wakeLock == null) {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LiteSearch:downloads").apply {
                setReferenceCounted(false)
            }
        }
        if (wakeLock?.isHeld == false) {
            runCatching { wakeLock?.acquire(60 * 60 * 1000L) }
        }
    }

    private fun releaseWakeLock() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
    }

    private fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            l10n("下载", "Downloads"),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = l10n("浏览器下载进度与结果", "Browser download progress and results")
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun buildSummaryNotification(): Notification {
        val activeTasks = DownloadStore.tasks.value.filter { active.containsKey(it.id) }
        val count = activeTasks.size
        val knownTotal = activeTasks.sumOf { if (it.totalBytes > 0L) it.totalBytes else 0L }
        val downloaded = activeTasks.sumOf { it.downloadedBytes.coerceAtLeast(0L) }
        val hasUnknown = activeTasks.any { it.totalBytes <= 0L }
        val totalKnown = knownTotal > 0L && !hasUnknown
        val percent = if (knownTotal > 0L) ((downloaded * 100L) / knownTotal).toInt().coerceIn(0, 100) else 0

        val title = when {
            count == 0 -> l10n("准备下载", "Preparing download")
            count == 1 -> activeTasks.first().fileName
            isChineseApp() -> "$count 个文件下载中"
            else -> "Downloading $count files"
        }
        val text = when {
            count == 0 -> l10n("准备中…", "Preparing…")
            totalKnown -> "$percent% · ${DownloadUtils.formatBytes(downloaded)} / ${DownloadUtils.formatBytes(knownTotal)}"
            else -> DownloadUtils.formatBytes(downloaded)
        }

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppPendingIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
        if (totalKnown) {
            builder.setProgress(100, percent, false)
        } else {
            builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    @Suppress("DEPRECATION")
    private fun updateTaskNotification(task: DownloadTask) {
        val fraction = task.progressFraction
        val percent = fraction?.let { (it * 100f).toInt().coerceIn(0, 100) }
        val parts = mutableListOf<String>()
        if (percent != null) parts.add("$percent%")
        val downloadedText = DownloadUtils.formatBytes(task.downloadedBytes)
        val totalText = if (task.totalBytes > 0L) DownloadUtils.formatBytes(task.totalBytes) else null
        parts.add(if (totalText != null) "$downloadedText / $totalText" else downloadedText)
        val speedText = DownloadUtils.formatSpeed(task.speedBytesPerSec)
        if (speedText.isNotEmpty()) parts.add(speedText)

        val pauseIntent = servicePendingIntent(task.id, ACTION_PAUSE, task.id.hashCode() + 1)
        val cancelIntent = servicePendingIntent(task.id, ACTION_CANCEL, task.id.hashCode() + 2)

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(task.fileName)
            .setContentText(parts.joinToString(" · "))
            .setContentIntent(openAppPendingIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_media_pause),
                    l10n("暂停", "Pause"),
                    pauseIntent
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                    l10n("取消", "Cancel"),
                    cancelIntent
                ).build()
            )
        if (fraction != null) {
            builder.setProgress(100, percent ?: 0, false)
        } else {
            builder.setProgress(0, 0, true)
        }
        notificationManager.notify(taskNotificationId(task.id), builder.build())
    }

    private fun showCompletedNotification(task: DownloadTask) {
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(l10n("下载完成", "Download complete"))
            .setContentText(task.fileName)
            .setContentIntent(openAppPendingIntent())
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        notificationManager.notify(taskNotificationId(task.id), notification)
    }

    private fun showFailedNotification(task: DownloadTask) {
        val retryIntent = foregroundServicePendingIntent(task.id, ACTION_RESUME, task.id.hashCode() + 3)
        val body = "${task.fileName}\n${task.error.orEmpty()}"
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(l10n("下载失败", "Download failed"))
            .setContentText("${task.fileName} · ${task.error.orEmpty()}")
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(openAppPendingIntent())
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_media_play),
                    l10n("重试", "Retry"),
                    retryIntent
                ).build()
            )
            .build()
        notificationManager.notify(taskNotificationId(task.id), notification)
    }

    private fun openAppPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun servicePendingIntent(taskId: String, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, DownloadService::class.java).apply {
            this.action = action
            putExtra(EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun foregroundServicePendingIntent(taskId: String, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, DownloadService::class.java).apply {
            this.action = action
            putExtra(EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getForegroundService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun taskNotificationId(taskId: String): Int {
        return 0x51000000 or (taskId.hashCode() and 0x00FFFFFF)
    }

    private fun isChineseApp(): Boolean {
        val pref = getSharedPreferences("litesearch_prefs", Context.MODE_PRIVATE)
            .getString("app_language", "system")
        return when (pref) {
            "zh" -> true
            "en" -> false
            else -> Locale.getDefault().language.lowercase(Locale.ROOT).startsWith("zh")
        }
    }

    private fun l10n(zh: String, en: String): String = if (isChineseApp()) zh else en

    override fun onDestroy() {
        super.onDestroy()
        releaseWakeLock()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
