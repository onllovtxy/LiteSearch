/*
 * Multi-threaded HTTP range downloader for LiteSearch.
 *
 * Adapted from SFDownloader (https://github.com/Verevka-Paganini/SFDownloader)
 * Copyright (c) 2026 Verevka-Paganini
 * Licensed under the MIT License. See THIRD_PARTY_NOTICES.md for the full text.
 *
 * Changes from the original: generic HTTP downloads (not SourceForge-specific),
 * WebView cookies/User-Agent/Referer support, Accept-Encoding: identity,
 * adaptive thread counts, ETag/Last-Modified resume validation, and MediaStore export.
 */
package com.litesearch.app.download

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.Collections
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class MultiThreadDownloader(
    private val context: Context,
    private val taskId: String,
    private val url: String,
    private val suggestedFileName: String?,
    private val suggestedMimeType: String?,
    private val referer: String?,
    private val userAgent: String?,
    private val maxThreads: Int = 6,
    private val listener: Listener
) {

    interface Listener {
        fun onPrepared(fileName: String, mimeType: String, totalBytes: Long, finalUrl: String)
        fun onProgress(downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long)
        fun onPaused(downloadedBytes: Long, totalBytes: Long)
        fun onCompleted(fileName: String, savedUri: String?, savedPath: String?)
        fun onFailed(message: String)
    }

    private class DownloadException(message: String) : IOException(message)

    private data class Chunk(
        val start: Long,
        val end: Long,
        val current: AtomicLong
    )

    private data class ProbeResult(
        val finalUrl: String,
        val totalBytes: Long,
        val supportsRanges: Boolean,
        val contentType: String?,
        val contentDisposition: String?,
        val etag: String?,
        val lastModified: String?
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val paused = AtomicBoolean(false)
    private val cancelled = AtomicBoolean(false)
    private val activeConnections: MutableSet<HttpURLConnection> =
        Collections.newSetFromMap(ConcurrentHashMap())
    private val tmpDir: File = DownloadFiles.tempDir(context)
    private val partFile = File(tmpDir, "$taskId.part")
    private val metaFile = File(tmpDir, "$taskId.meta")

    @Volatile
    private var started = false

    fun start() {
        synchronized(this) {
            if (started) return
            started = true
        }
        Thread({ runDownload() }, "litesearch-download-$taskId").start()
    }

    fun pause() {
        paused.set(true)
        disconnectActive()
    }

    fun cancel() {
        cancelled.set(true)
        disconnectActive()
    }

    private fun disconnectActive() {
        activeConnections.forEach { conn -> runCatching { conn.disconnect() } }
    }

    private fun runDownload() {
        var totalBytes = -1L
        var ranged = false
        var chunks: List<Chunk> = emptyList()
        var lastProbe: ProbeResult? = null
        try {
            val probe = probe(url)
            lastProbe = probe
            totalBytes = probe.totalBytes
            ranged = probe.supportsRanges && totalBytes > 0L
            val mimeType = resolveMimeType(probe.contentType, suggestedMimeType, probe.finalUrl)
            val fileName = DownloadUtils.chooseFileName(
                suggestedName = suggestedFileName,
                contentDisposition = probe.contentDisposition,
                finalUrl = probe.finalUrl,
                mimeType = mimeType
            )
            post { listener.onPrepared(fileName, mimeType, totalBytes, probe.finalUrl) }

            if (checkStoppedBeforeStart(totalBytes)) return

            if (ranged) {
                val resumed = loadMeta(probe, totalBytes)
                if (resumed != null && partFile.exists() && partFile.length() == totalBytes) {
                    chunks = resumed
                } else {
                    deleteTemporaryFiles()
                    val threads = DownloadUtils.chooseThreadCount(totalBytes, maxThreads)
                    chunks = buildChunks(totalBytes, threads)
                    RandomAccessFile(partFile, "rw").use { raf ->
                        if (raf.length() != totalBytes) raf.setLength(totalBytes)
                    }
                    saveMeta(probe, chunks)
                }
            } else {
                // Plain streamed download: ranges are unsupported, so a partial file cannot be resumed.
                deleteTemporaryFiles()
                chunks = listOf(Chunk(start = 0L, end = -1L, current = AtomicLong(0L)))
            }

            val reporter = startReporter(if (ranged) probe else null, chunks, totalBytes)
            try {
                if (ranged) {
                    val activeChunks = chunks.filter { it.current.get() <= it.end }
                    if (activeChunks.isNotEmpty()) {
                        val pool = Executors.newFixedThreadPool(activeChunks.size) { runnable ->
                            Thread(runnable, "litesearch-chunk-$taskId").apply { isDaemon = true }
                        }
                        try {
                            val futures = activeChunks.map { chunk ->
                                pool.submit { downloadRangeChunk(probe.finalUrl, chunk) }
                            }
                            futures.forEach { future ->
                                try {
                                    future.get()
                                } catch (e: ExecutionException) {
                                    throw (e.cause as? Exception) ?: e
                                }
                            }
                        } finally {
                            pool.shutdownNow()
                        }
                    }
                } else {
                    downloadStream(probe.finalUrl, totalBytes, chunks.first())
                }
            } finally {
                stopReporter(reporter)
            }

            if (cancelled.get()) {
                deleteTemporaryFiles()
                return
            }
            if (paused.get()) {
                if (ranged) saveMeta(probe, chunks)
                val downloaded = downloadedBytes(chunks)
                post { listener.onPaused(downloaded, totalBytes) }
                return
            }

            verifyComplete(ranged, chunks, totalBytes)

            val saved = DownloadSaver.saveToDownloads(context, partFile, fileName, mimeType)
            deleteTemporaryFiles()
            post { listener.onCompleted(saved.fileName, saved.uri, saved.path) }
        } catch (e: Exception) {
            if (cancelled.get()) {
                deleteTemporaryFiles()
                return
            }
            if (paused.get()) {
                val probe = lastProbe
                if (ranged && probe != null && chunks.isNotEmpty()) saveMeta(probe, chunks)
                val downloaded = downloadedBytes(chunks)
                post { listener.onPaused(downloaded, totalBytes) }
                return
            }
            // Keep .part/.meta around: a ranged task can resume from where it stopped on retry.
            post { listener.onFailed(errorMessage(e)) }
        }
    }

    private fun checkStoppedBeforeStart(totalBytes: Long): Boolean {
        if (cancelled.get()) {
            deleteTemporaryFiles()
            return true
        }
        if (paused.get()) {
            val downloaded = downloadedBytes(emptyList())
            post { listener.onPaused(downloaded, totalBytes) }
            return true
        }
        return false
    }

    private fun verifyComplete(ranged: Boolean, chunks: List<Chunk>, totalBytes: Long) {
        if (ranged) {
            val complete = chunks.all { it.current.get() > it.end }
            if (!complete) throw DownloadException("下载不完整，请重试")
            if (totalBytes > 0L && partFile.length() != totalBytes) {
                throw DownloadException("文件大小校验失败")
            }
        } else {
            val downloaded = downloadedBytes(chunks)
            if (totalBytes > 0L && downloaded != totalBytes) {
                throw DownloadException("文件大小校验失败")
            }
        }
    }

    private fun buildChunks(totalBytes: Long, threads: Int): List<Chunk> {
        if (threads <= 1 || totalBytes <= 0L) {
            return listOf(Chunk(0L, totalBytes - 1L, AtomicLong(0L)))
        }
        val chunkSize = totalBytes / threads
        return List(threads) { index ->
            val start = index * chunkSize
            val end = if (index == threads - 1) totalBytes - 1L else start + chunkSize - 1L
            Chunk(start, end, AtomicLong(start))
        }
    }

    private fun downloadedBytes(chunks: List<Chunk>): Long =
        chunks.sumOf { (it.current.get() - it.start).coerceAtLeast(0L) }

    private fun startReporter(probe: ProbeResult?, chunks: List<Chunk>, totalBytes: Long): Thread {
        val reporter = Thread({
            var lastTime = System.currentTimeMillis()
            var lastBytes = downloadedBytes(chunks)
            while (!Thread.currentThread().isInterrupted && !cancelled.get() && !paused.get()) {
                try {
                    Thread.sleep(400L)
                } catch (_: InterruptedException) {
                    break
                }
                val now = System.currentTimeMillis()
                val downloaded = downloadedBytes(chunks)
                val elapsed = (now - lastTime).coerceAtLeast(1L)
                val speed = ((downloaded - lastBytes).coerceAtLeast(0L) * 1000L) / elapsed
                lastTime = now
                lastBytes = downloaded
                if (probe != null) saveMeta(probe, chunks)
                if (!cancelled.get() && !paused.get()) {
                    post { listener.onProgress(downloaded, totalBytes, speed) }
                }
            }
        }, "litesearch-report-$taskId").apply {
            isDaemon = true
            start()
        }
        return reporter
    }

    private fun stopReporter(reporter: Thread) {
        reporter.interrupt()
        runCatching { reporter.join(600L) }
    }

    private fun probe(initialUrl: String): ProbeResult {
        var currentUrl = initialUrl
        var redirects = 0
        while (true) {
            if (cancelled.get() || paused.get()) throw DownloadException("已停止")
            val conn = openConnection(currentUrl, range = "bytes=0-0")
            try {
                val code = conn.responseCode
                if (code in REDIRECT_CODES) {
                    val location = conn.getHeaderField("Location")
                    if (location.isNullOrBlank()) throw DownloadException("HTTP $code")
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                    if (redirects > MAX_REDIRECTS) throw DownloadException("重定向次数过多")
                    continue
                }

                val contentType = conn.contentType
                val contentDisposition = conn.getHeaderField("Content-Disposition")
                val etag = conn.getHeaderField("ETag")
                val lastModified = conn.getHeaderField("Last-Modified")

                when {
                    code == HttpURLConnection.HTTP_PARTIAL -> {
                        // Only trust 206 sizing when Content-Range carries the full total.
                        val total = parseContentRangeTotal(conn.getHeaderField("Content-Range")) ?: -1L
                        return ProbeResult(
                            finalUrl = currentUrl,
                            totalBytes = total,
                            supportsRanges = total > 0L,
                            contentType = contentType,
                            contentDisposition = contentDisposition,
                            etag = etag,
                            lastModified = lastModified
                        )
                    }
                    code == HttpURLConnection.HTTP_OK -> {
                        return ProbeResult(
                            finalUrl = currentUrl,
                            totalBytes = conn.contentLengthLong,
                            supportsRanges = false,
                            contentType = contentType,
                            contentDisposition = contentDisposition,
                            etag = etag,
                            lastModified = lastModified
                        )
                    }
                    code == 416 -> {
                        // Range not satisfiable — probably an empty file; fall back to a plain GET.
                        return ProbeResult(
                            finalUrl = currentUrl,
                            totalBytes = -1L,
                            supportsRanges = false,
                            contentType = contentType,
                            contentDisposition = contentDisposition,
                            etag = etag,
                            lastModified = lastModified
                        )
                    }
                    else -> throw DownloadException("HTTP $code")
                }
            } finally {
                runCatching { conn.disconnect() }
            }
        }
    }

    private fun downloadRangeChunk(finalUrl: String, chunk: Chunk) {
        val startOffset = chunk.current.get()
        if (startOffset > chunk.end) return
        val conn = openConnection(finalUrl, range = "bytes=$startOffset-${chunk.end}")
        activeConnections.add(conn)
        try {
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_PARTIAL) {
                if (code == HttpURLConnection.HTTP_OK) {
                    throw DownloadException("服务器不支持多线程分段下载")
                }
                throw DownloadException("HTTP $code")
            }
            val rangeStart = parseContentRangeStart(conn.getHeaderField("Content-Range"))
            if (rangeStart != null && rangeStart != startOffset) {
                throw DownloadException("服务器返回的分段位置不匹配")
            }
            var remaining = chunk.end - startOffset + 1L
            RandomAccessFile(partFile, "rw").use { raf ->
                raf.seek(startOffset)
                conn.inputStream.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (remaining > 0L) {
                        if (cancelled.get() || paused.get()) return
                        val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                        val read = input.read(buffer, 0, toRead)
                        if (read < 0) throw DownloadException("连接提前中断")
                        if (read == 0) continue
                        raf.write(buffer, 0, read)
                        chunk.current.addAndGet(read.toLong())
                        remaining -= read.toLong()
                    }
                }
            }
        } catch (e: IOException) {
            if (cancelled.get() || paused.get()) return
            throw e
        } finally {
            activeConnections.remove(conn)
            runCatching { conn.disconnect() }
        }
    }

    private fun downloadStream(finalUrl: String, totalBytes: Long, chunk: Chunk) {
        val conn = openConnection(finalUrl, range = null)
        activeConnections.add(conn)
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw DownloadException("HTTP $code")
            conn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        if (cancelled.get() || paused.get()) return
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read == 0) continue
                        output.write(buffer, 0, read)
                        chunk.current.addAndGet(read.toLong())
                    }
                }
            }
            if (totalBytes > 0L && chunk.current.get() != totalBytes) {
                throw DownloadException("下载不完整，请重试")
            }
        } catch (e: IOException) {
            if (cancelled.get() || paused.get()) return
            throw e
        } finally {
            activeConnections.remove(conn)
            runCatching { conn.disconnect() }
        }
    }

    private fun openConnection(targetUrl: String, range: String?): HttpURLConnection {
        val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = false
            connectTimeout = 15_000
            readTimeout = 30_000
            // identity keeps byte offsets aligned with Content-Length / Range
            setRequestProperty("Accept-Encoding", "identity")
            setRequestProperty("Accept", "*/*")
            setRequestProperty("User-Agent", userAgent?.takeIf { it.isNotBlank() } ?: DEFAULT_USER_AGENT)
            referer?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Referer", it) }
            if (range != null) setRequestProperty("Range", range)
        }
        cookieHeaderFor(targetUrl)?.takeIf { it.isNotBlank() }?.let {
            conn.setRequestProperty("Cookie", it)
        }
        return conn
    }

    /**
     * WebView's CookieManager should be touched on the main thread; probe/worker threads
     * hop to the main looper briefly to read the cookie header for the current URL.
     */
    private fun cookieHeaderFor(targetUrl: String): String? {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return runCatching { CookieManager.getInstance().getCookie(targetUrl) }.getOrNull()
        }
        val latch = CountDownLatch(1)
        var cookie: String? = null
        val posted = mainHandler.post {
            cookie = runCatching { CookieManager.getInstance().getCookie(targetUrl) }.getOrNull()
            latch.countDown()
        }
        if (posted) {
            runCatching { latch.await(1500L, TimeUnit.MILLISECONDS) }
        }
        return cookie
    }

    private fun resolveMimeType(probeType: String?, suggestedType: String?, finalUrl: String): String {
        val fromProbe = probeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val fromHint = suggestedType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val notGeneric = { value: String -> value.isNotEmpty() && value != "application/octet-stream" }
        if (notGeneric(fromProbe)) return fromProbe
        if (notGeneric(fromHint)) return fromHint
        val ext = DownloadUtils.fileNameFromUrl(finalUrl)?.substringAfterLast('.', "")?.lowercase(Locale.ROOT).orEmpty()
        if (ext.isNotEmpty()) {
            val guessed = runCatching { MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) }.getOrNull()
            if (!guessed.isNullOrBlank()) return guessed
        }
        return when {
            fromProbe.isNotEmpty() -> fromProbe
            fromHint.isNotEmpty() -> fromHint
            else -> "application/octet-stream"
        }
    }

    private fun saveMeta(probe: ProbeResult, chunks: List<Chunk>) {
        runCatching {
            val array = JSONArray()
            chunks.forEach { chunk ->
                array.put(JSONArray().apply {
                    put(chunk.start)
                    put(chunk.current.get())
                    put(chunk.end)
                })
            }
            val obj = JSONObject().apply {
                put("total", probe.totalBytes)
                probe.etag?.let { put("etag", it) }
                probe.lastModified?.let { put("lastModified", it) }
                put("chunks", array)
            }
            metaFile.writeText(obj.toString())
        }
    }

    private fun loadMeta(probe: ProbeResult, totalBytes: Long): List<Chunk>? {
        if (!metaFile.exists()) return null
        return runCatching {
            val obj = JSONObject(metaFile.readText())
            if (obj.optLong("total", -1L) != totalBytes) return null
            val savedEtag = obj.optString("etag").takeIf { it.isNotBlank() }
            if (savedEtag != null && probe.etag != null && savedEtag != probe.etag) return null
            val savedLastModified = obj.optString("lastModified").takeIf { it.isNotBlank() }
            if (savedLastModified != null && probe.lastModified != null && savedLastModified != probe.lastModified) return null
            val array = obj.optJSONArray("chunks") ?: return null
            val loaded = ArrayList<Chunk>(array.length())
            var expectedStart = 0L
            for (i in 0 until array.length()) {
                val item = array.optJSONArray(i) ?: return null
                val start = item.optLong(0)
                val current = item.optLong(1)
                val end = item.optLong(2)
                if (start != expectedStart || end < start || current < start || current > end + 1L) return null
                expectedStart = end + 1L
                loaded.add(Chunk(start, end, AtomicLong(current)))
            }
            if (expectedStart != totalBytes || loaded.isEmpty()) return null
            loaded
        }.getOrNull()
    }

    private fun deleteTemporaryFiles() {
        runCatching { partFile.delete() }
        runCatching { metaFile.delete() }
    }

    private fun parseContentRangeTotal(header: String?): Long? {
        if (header.isNullOrBlank()) return null
        val totalPart = header.substringAfterLast('/', "").trim()
        if (totalPart.isEmpty() || totalPart == "*") return null
        return totalPart.toLongOrNull()
    }

    private fun parseContentRangeStart(header: String?): Long? {
        val value = header?.trim().orEmpty()
        val space = value.indexOf(' ')
        if (space < 0) return null
        val rangePart = value.substring(space + 1).substringBefore('/')
        return rangePart.substringBefore('-').trim().toLongOrNull()
    }

    private fun errorMessage(error: Throwable): String {
        val message = error.message.orEmpty()
        return when {
            error is DownloadException -> message.ifBlank { "下载失败" }
            error is UnknownHostException -> "无法解析服务器地址"
            error is SocketTimeoutException -> "连接超时"
            error is ConnectException -> "无法连接服务器"
            message.contains("Unable to resolve host", ignoreCase = true) -> "无法解析服务器地址"
            message.contains("timed out", ignoreCase = true) || message.contains("timeout", ignoreCase = true) -> "连接超时"
            message.contains("Failed to connect", ignoreCase = true) -> "无法连接服务器"
            else -> message.ifBlank { error.javaClass.simpleName }
        }
    }

    private fun post(action: () -> Unit) {
        mainHandler.post {
            if (!cancelled.get()) action()
        }
    }

    private companion object {
        const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        const val MAX_REDIRECTS = 8
        val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
