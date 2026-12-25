package com.litesearch.app.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlin.coroutines.coroutineContext

data class DownloadMirror(
    val name: String,
    val prefix: String
) {
    fun wrapUrl(githubUrl: String): String =
        if (prefix.isEmpty()) githubUrl else "$prefix$githubUrl"
}

data class ReleaseInfo(
    val versionName: String,
    val tagName: String,
    val apkUrl: String,
    val releaseNotes: String = "",
    val expectedSizeBytes: Long = -1L
)

data class MirrorSpeedResult(
    val mirror: DownloadMirror,
    val elapsedMs: Long,
    val bytesRead: Int
) {
    val bytesPerSecond: Double
        get() = if (elapsedMs <= 0L) bytesRead.toDouble() * 1000.0 else bytesRead.toDouble() * 1000.0 / elapsedMs
}

object AppUpdater {

    private const val REPO_OWNER = "onllovtxy"
    private const val REPO_NAME = "LiteSearch"
    private const val LATEST_API_URL = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    private const val RAW_GRADLE_URL = "https://raw.githubusercontent.com/$REPO_OWNER/$REPO_NAME/main/app/build.gradle.kts"
    private const val USER_AGENT = "LiteSearchAndroid/1.0"
    private const val PROBE_BYTES = 65_536

    /**
     * Direct GitHub + 6 verified live GitHub release download mirrors.
     * All mirrors are raced in parallel before downloading so the fastest reachable node is chosen automatically.
     */
    val DOWNLOAD_MIRRORS: List<DownloadMirror> = listOf(
        DownloadMirror(name = "GitHub", prefix = ""),
        DownloadMirror(name = "gh-proxy.com", prefix = "https://gh-proxy.com/"),
        DownloadMirror(name = "ghproxy.net", prefix = "https://ghproxy.net/"),
        DownloadMirror(name = "hk.gh-proxy.com", prefix = "https://hk.gh-proxy.com/"),
        DownloadMirror(name = "cdn.gh-proxy.com", prefix = "https://cdn.gh-proxy.com/"),
        DownloadMirror(name = "edgeone.gh-proxy.com", prefix = "https://edgeone.gh-proxy.com/"),
        DownloadMirror(name = "ghfile.geekertao.top", prefix = "https://ghfile.geekertao.top/")
    )

    suspend fun checkLatestRelease(): ReleaseInfo = withContext(Dispatchers.IO) {
        // 1. Try official GitHub Releases API first
        runCatching { fetchFromGitHubApi() }.getOrNull()?.let { return@withContext it }

        // 2. Fallback for mainland China networks where api.github.com may be blocked:
        //    query app/build.gradle.kts through our built-in mirrors in parallel
        val mirrored = coroutineScope {
            DOWNLOAD_MIRRORS.filter { it.prefix.isNotEmpty() }.map { mirror ->
                async(Dispatchers.IO) {
                    runCatching { fetchFromMirroredGradle(mirror) }.getOrNull()
                }
            }.awaitAll().firstOrNull { it != null }
        }
        mirrored ?: throw IllegalStateException("无法获取更新信息")
    }

    private fun fetchFromGitHubApi(): ReleaseInfo {
        val text = fetchText(LATEST_API_URL, connectTimeoutMs = 7_000, readTimeoutMs = 8_000)
        val obj = JSONObject(text)
        val tag = obj.optString("tag_name").trim()
        val version = normalizeVersion(tag)
        if (version.isEmpty()) throw IllegalStateException("无效的版本号")

        val body = obj.optString("body").trim()
        val assets = obj.optJSONArray("assets")
        var apkUrl = ""
        var apkSize = -1L
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                val url = asset.optString("browser_download_url")
                if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("http")) {
                    apkUrl = url
                    apkSize = asset.optLong("size", -1L)
                    break
                }
            }
        }
        if (apkUrl.isEmpty()) {
            apkUrl = "https://github.com/$REPO_OWNER/$REPO_NAME/releases/download/$tag/LiteSearch-$tag.apk"
        }

        return ReleaseInfo(
            versionName = version,
            tagName = tag,
            apkUrl = apkUrl,
            releaseNotes = body,
            expectedSizeBytes = apkSize
        )
    }

    private fun fetchFromMirroredGradle(mirror: DownloadMirror): ReleaseInfo? {
        val text = fetchText(mirror.wrapUrl(RAW_GRADLE_URL), connectTimeoutMs = 6_000, readTimeoutMs = 7_000)
        val version = parseVersionNameFromGradle(text) ?: return null
        val tag = "v$version"
        return ReleaseInfo(
            versionName = version,
            tagName = tag,
            apkUrl = "https://github.com/$REPO_OWNER/$REPO_NAME/releases/download/$tag/LiteSearch-$tag.apk",
            releaseNotes = "",
            expectedSizeBytes = -1L
        )
    }

    internal fun parseVersionNameFromGradle(gradleText: String): String? {
        val match = Regex("""versionName\s*=\s*"([^"]+)"""").find(gradleText)
        return match?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    /**
     * Benchmarks direct GitHub + all 6 mirrors in parallel by downloading up to 64 KB
     * and verifying genuine APK (ZIP) magic bytes (PK\x03\x04).
     * Returns valid sources sorted fastest-first.
     */
    suspend fun benchmarkMirrors(apkUrl: String): List<MirrorSpeedResult> = coroutineScope {
        DOWNLOAD_MIRRORS.map { mirror ->
            async(Dispatchers.IO) {
                probeMirror(mirror, apkUrl)
            }
        }.awaitAll()
            .filterNotNull()
            .sortedByDescending { it.bytesPerSecond }
    }

    private fun probeMirror(mirror: DownloadMirror, apkUrl: String): MirrorSpeedResult? {
        val targetUrl = mirror.wrapUrl(apkUrl)
        val startNs = System.nanoTime()
        var conn: HttpURLConnection? = null
        return try {
            conn = openConnectionFollowingRedirects(
                rawUrl = targetUrl,
                connectTimeoutMs = 5_000,
                readTimeoutMs = 6_000,
                rangeHeader = "bytes=0-${PROBE_BYTES - 1}"
            )
            val code = conn.responseCode
            if (code != 200 && code != 206) return null

            val buffer = ByteArray(8192)
            var totalRead = 0
            val magic = ByteArray(4)
            var magicRead = 0

            conn.inputStream.use { input ->
                while (totalRead < PROBE_BYTES) {
                    val toRead = minOf(buffer.size, PROBE_BYTES - totalRead)
                    val n = input.read(buffer, 0, toRead)
                    if (n <= 0) break
                    if (magicRead < 4) {
                        val copyLen = minOf(4 - magicRead, n)
                        System.arraycopy(buffer, 0, magic, magicRead, copyLen)
                        magicRead += copyLen
                    }
                    totalRead += n
                }
            }

            if (!isApkMagic(magic, magicRead) || totalRead < 1024) return null
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            MirrorSpeedResult(mirror = mirror, elapsedMs = elapsedMs, bytesRead = totalRead)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Downloads the APK using the fastest verified mirrors (falling back automatically if a mirror fails).
     */
    suspend fun downloadApk(
        context: Context,
        release: ReleaseInfo,
        rankedMirrors: List<MirrorSpeedResult>,
        onSourceSelected: (DownloadMirror, Long?) -> Unit,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean old APKs in updates cache
        updatesDir.listFiles()?.forEach { f ->
            if (f.name != "LiteSearch-${release.tagName}.apk") f.delete()
        }
        val destFile = File(updatesDir, "LiteSearch-${release.tagName}.apk")
        val partFile = File(updatesDir, "LiteSearch-${release.tagName}.apk.part")

        val candidates: List<Pair<DownloadMirror, Long?>> = if (rankedMirrors.isNotEmpty()) {
            rankedMirrors.map { it.mirror to it.elapsedMs }
        } else {
            DOWNLOAD_MIRRORS.map { it to null }
        }

        var lastError: Exception? = null
        for ((mirror, latencyMs) in candidates) {
            coroutineContext.ensureActive()
            onSourceSelected(mirror, latencyMs)
            partFile.delete()

            var conn: HttpURLConnection? = null
            try {
                conn = openConnectionFollowingRedirects(
                    rawUrl = mirror.wrapUrl(release.apkUrl),
                    connectTimeoutMs = 10_000,
                    readTimeoutMs = 25_000
                )
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code")
                }

                val contentLength = conn.contentLengthLong.takeIf { it > 0L } ?: release.expectedSizeBytes
                var downloaded = 0L
                val magic = ByteArray(4)
                var magicRead = 0

                BufferedInputStream(conn.inputStream).use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        var lastEmit = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buf)
                            if (n <= 0) break
                            if (magicRead < 4) {
                                val copyLen = minOf(4 - magicRead, n)
                                System.arraycopy(buf, 0, magic, magicRead, copyLen)
                                magicRead += copyLen
                                if (magicRead == 4 && !isApkMagic(magic, 4)) {
                                    throw IllegalStateException("非有效 APK 文件")
                                }
                            }
                            output.write(buf, 0, n)
                            downloaded += n
                            val now = System.nanoTime()
                            if (now - lastEmit >= 80_000_000L) {
                                lastEmit = now
                                onProgress(downloaded, contentLength)
                            }
                        }
                        output.flush()
                    }
                }

                if (!isApkMagic(magic, magicRead) || downloaded < 100_000L) {
                    throw IllegalStateException("安装包校验失败")
                }
                onProgress(downloaded, if (contentLength > 0L) contentLength else downloaded)
                if (destFile.exists()) destFile.delete()
                if (!partFile.renameTo(destFile)) {
                    partFile.copyTo(destFile, overwrite = true)
                    partFile.delete()
                }
                return@withContext destFile
            } catch (e: Exception) {
                partFile.delete()
                lastError = e
            } finally {
                conn?.disconnect()
            }
        }
        throw lastError ?: IllegalStateException("下载失败")
    }

    fun buildInstallIntent(context: Context, apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    internal fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V")

    internal fun compareVersions(a: String, b: String): Int {
        val partsA = normalizeVersion(a).split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val partsB = normalizeVersion(b).split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    private fun isApkMagic(bytes: ByteArray, length: Int): Boolean {
        return length >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() &&
            bytes[3] == 0x04.toByte()
    }

    private fun fetchText(rawUrl: String, connectTimeoutMs: Int, readTimeoutMs: Int): String {
        val conn = openConnectionFollowingRedirects(rawUrl, connectTimeoutMs, readTimeoutMs)
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            return readStreamUtf8(conn.inputStream)
        } finally {
            conn.disconnect()
        }
    }

    private fun readStreamUtf8(stream: InputStream): String {
        return stream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
    }

    private fun openConnectionFollowingRedirects(
        rawUrl: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        rangeHeader: String? = null
    ): HttpURLConnection {
        var currentUrl = rawUrl
        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "*/*")
                if (rangeHeader != null) {
                    setRequestProperty("Range", rangeHeader)
                }
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) throw IllegalStateException("Empty redirect")
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }
}
