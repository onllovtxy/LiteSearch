package com.litesearch.app.download

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Pure helper functions for the downloader (no Android dependencies so they can be unit tested).
 */
object DownloadUtils {

    private val DISPOSITION_STAR = Regex("(?i)filename\\*\\s*=\\s*([^;]+)")
    private val DISPOSITION_PLAIN = Regex("(?i)filename\\s*=\\s*(?:\"((?:[^\"\\\\]|\\\\.)*)\"|([^;]+))")
    private val ESCAPED_CHAR = Regex("\\\\(.)")
    private val INVALID_FILE_CHARS = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")
    private val WHITESPACE = Regex("\\s+")
    private val SERVER_SCRIPT_EXTENSIONS = listOf(".php", ".asp", ".aspx", ".jsp", ".cgi", ".do")

    private val MIME_EXTENSIONS = mapOf(
        "application/pdf" to "pdf",
        "application/zip" to "zip",
        "application/x-zip-compressed" to "zip",
        "application/vnd.android.package-archive" to "apk",
        "application/json" to "json",
        "application/xml" to "xml",
        "text/plain" to "txt",
        "text/html" to "html",
        "text/css" to "css",
        "text/csv" to "csv",
        "image/jpeg" to "jpg",
        "image/png" to "png",
        "image/gif" to "gif",
        "image/webp" to "webp",
        "image/svg+xml" to "svg",
        "video/mp4" to "mp4",
        "video/webm" to "webm",
        "audio/mpeg" to "mp3",
        "audio/mp4" to "m4a",
        "audio/ogg" to "ogg",
        "application/epub+zip" to "epub",
        "application/msword" to "doc",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" to "docx",
        "application/vnd.ms-excel" to "xls",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" to "xlsx",
        "application/vnd.ms-powerpoint" to "ppt",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation" to "pptx",
        "application/x-rar-compressed" to "rar",
        "application/x-7z-compressed" to "7z",
        "application/gzip" to "gz",
        "application/x-tar" to "tar"
    )

    fun parseContentDisposition(header: String?): String? {
        if (header.isNullOrBlank()) return null
        DISPOSITION_STAR.find(header)?.let { match ->
            val raw = match.groupValues[1].trim().trim('"')
            val parts = raw.split("'", limit = 3)
            val encoded = if (parts.size == 3) parts[2] else raw
            val decoded = runCatching {
                URLDecoder.decode(encoded.replace("+", "%2B"), StandardCharsets.UTF_8.name())
            }.getOrNull()
            if (!decoded.isNullOrBlank()) return decoded
        }
        DISPOSITION_PLAIN.find(header)?.let { match ->
            val raw = match.groupValues[1].ifEmpty { match.groupValues[2] }
                .replace(ESCAPED_CHAR, "$1")
                .trim()
            if (raw.isNotEmpty()) {
                val decoded = if (raw.contains('%')) {
                    runCatching {
                        URLDecoder.decode(raw.replace("+", "%2B"), StandardCharsets.UTF_8.name())
                    }.getOrNull()
                } else {
                    null
                }
                return decoded ?: raw
            }
        }
        return null
    }

    fun sanitizeFileName(raw: String): String? {
        var name = raw
            .replace(INVALID_FILE_CHARS, "_")
            .replace(WHITESPACE, " ")
            .trim()
            .trim('.')
            .trim()
        if (name.isEmpty()) return null
        if (name.length > 120) {
            val dot = name.lastIndexOf('.')
            name = if (dot in 1 until name.length - 1 && name.length - dot <= 12) {
                name.take(120 - (name.length - dot)) + name.substring(dot)
            } else {
                name.take(120)
            }
        }
        return name.ifBlank { null }
    }

    fun fileNameFromUrl(rawUrl: String): String? {
        val noFragment = rawUrl.substringBefore('#')
        val noQuery = noFragment.substringBefore('?')
        val path = runCatching { URI(noQuery).rawPath }.getOrNull() ?: noQuery
        val segment = path.trimEnd('/').substringAfterLast('/')
        if (segment.isBlank()) return null
        val decoded = runCatching {
            URLDecoder.decode(segment.replace("+", "%2B"), StandardCharsets.UTF_8.name())
        }.getOrDefault(segment)
        return sanitizeFileName(decoded)
    }

    fun extensionForMime(mimeType: String?): String? {
        val normalized = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT) ?: return null
        return MIME_EXTENSIONS[normalized]
    }

    /**
     * Picks a file name using: Content-Disposition > explicit hint > URL path > "download",
     * then appends a known extension if the chosen name has none.
     */
    fun chooseFileName(
        suggestedName: String?,
        contentDisposition: String?,
        finalUrl: String,
        mimeType: String?
    ): String {
        var name = sequenceOf(
            parseContentDisposition(contentDisposition),
            suggestedName,
            fileNameFromUrl(finalUrl)
        ).mapNotNull { sanitizeFileName(it ?: return@mapNotNull null) }.firstOrNull() ?: "download"

        val ext = extensionForMime(mimeType)
        if (ext != null) {
            if (!name.contains('.')) {
                name = "$name.$ext"
            } else {
                // URLs like /download.php often describe a PDF/ZIP via Content-Type instead.
                val serverScriptExt = SERVER_SCRIPT_EXTENSIONS
                    .firstOrNull { name.endsWith(it, ignoreCase = true) }
                if (serverScriptExt != null) {
                    name = name.dropLast(serverScriptExt.length) + ".$ext"
                }
            }
        }
        return name
    }

    /** 1 thread for tiny/unknown files, then 2..maxThreads scaled by size (2 threads per MB, capped). */
    fun chooseThreadCount(totalBytes: Long, maxThreads: Int = 6): Int {
        if (totalBytes <= 0L || maxThreads <= 1) return 1
        if (totalBytes < 512L * 1024L) return 1
        val bySize = (totalBytes / (1024L * 1024L)).toInt().coerceAtLeast(2)
        return bySize.coerceAtMost(maxThreads)
    }

    fun uniqueDownloadName(desired: String, exists: (String) -> Boolean): String {
        if (!exists(desired)) return desired
        val dot = desired.lastIndexOf('.')
        val base = if (dot > 0) desired.substring(0, dot) else desired
        val ext = if (dot > 0) desired.substring(dot) else ""
        var index = 1
        while (index <= 10_000) {
            val candidate = "$base ($index)$ext"
            if (!exists(candidate)) return candidate
            index++
        }
        return "$base (${System.currentTimeMillis()})$ext"
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "—"
        if (bytes < 1024L) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble() / 1024.0
        var unitIndex = 0
        while (value >= 1024.0 && unitIndex < units.lastIndex) {
            value /= 1024.0
            unitIndex++
        }
        return when {
            value >= 100.0 -> String.format(Locale.US, "%.0f %s", value, units[unitIndex])
            value >= 10.0 -> String.format(Locale.US, "%.1f %s", value, units[unitIndex])
            else -> String.format(Locale.US, "%.2f %s", value, units[unitIndex])
        }
    }

    fun formatSpeed(bytesPerSecond: Long): String {
        if (bytesPerSecond <= 0L) return ""
        return "${formatBytes(bytesPerSecond)}/s"
    }
}
