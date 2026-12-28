package com.litesearch.app

import com.litesearch.app.browser.BrowserUtils
import com.litesearch.app.download.DownloadUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserAndDownloadUtilsTest {

    private val search: (String) -> String = { q -> "https://search.example/?q=$q" }

    @Test
    fun addressResolutionHandlesUrlsHostsAndQueries() {
        assertEquals(
            "https://example.com/path?x=1",
            BrowserUtils.resolveAddressInput("https://example.com/path?x=1", search)
        )
        assertEquals(
            "http://example.com",
            BrowserUtils.resolveAddressInput(" http://example.com ", search)
        )
        assertEquals(
            "https://example.com/path",
            BrowserUtils.resolveAddressInput("example.com/path", search)
        )
        assertEquals(
            "https://localhost:8080/test",
            BrowserUtils.resolveAddressInput("localhost:8080/test", search)
        )
        assertEquals(
            "https://192.168.1.10:8080",
            BrowserUtils.resolveAddressInput("192.168.1.10:8080", search)
        )
        assertEquals(
            "https://search.example/?q=hello world",
            BrowserUtils.resolveAddressInput("hello world", search)
        )
        assertEquals(
            "https://search.example/?q=kotlin",
            BrowserUtils.resolveAddressInput("kotlin", search)
        )
        assertEquals(
            "https://search.example/?q=天气",
            BrowserUtils.resolveAddressInput("天气", search)
        )
        assertEquals(
            "mailto:test@example.com",
            BrowserUtils.resolveAddressInput("mailto:test@example.com", search)
        )
        assertNull(BrowserUtils.resolveAddressInput("   ", search))
    }

    @Test
    fun looksLikeUrlDistinguishesHostsFromQueries() {
        assertTrue(BrowserUtils.looksLikeUrl("example.com"))
        assertTrue(BrowserUtils.looksLikeUrl("https://example.com"))
        assertTrue(BrowserUtils.looksLikeUrl("localhost:3000"))
        assertFalse(BrowserUtils.looksLikeUrl("hello"))
        assertFalse(BrowserUtils.looksLikeUrl("hello world"))
        assertFalse(BrowserUtils.looksLikeUrl("example.com/a b"))
    }

    @Test
    fun contentDispositionFilenameParsing() {
        assertEquals(
            "report final.pdf",
            DownloadUtils.parseContentDisposition("attachment; filename=\"report final.pdf\"")
        )
        assertEquals(
            "中文文件.pdf",
            DownloadUtils.parseContentDisposition("attachment; filename*=UTF-8''%E4%B8%AD%E6%96%87%E6%96%87%E4%BB%B6.pdf")
        )
        assertEquals(
            "优先.txt",
            DownloadUtils.parseContentDisposition(
                "attachment; filename=\"fallback.txt\"; filename*=UTF-8''%E4%BC%98%E5%85%88.txt"
            )
        )
        assertEquals(
            "plain.zip",
            DownloadUtils.parseContentDisposition("inline; filename=plain.zip")
        )
        assertNull(DownloadUtils.parseContentDisposition(null))
        assertNull(DownloadUtils.parseContentDisposition("attachment"))
    }

    @Test
    fun fileNameSelectionAndSanitizing() {
        assertEquals("My File.pdf", DownloadUtils.fileNameFromUrl("https://example.com/files/My%20File.pdf?token=1#x"))
        assertNull(DownloadUtils.fileNameFromUrl("https://example.com/"))
        assertEquals("a_b_c_d_.txt", DownloadUtils.sanitizeFileName("a/b\\c:d?.txt"))
        assertNull(DownloadUtils.sanitizeFileName(" ... "))

        assertEquals(
            "disposition.pdf",
            DownloadUtils.chooseFileName(
                suggestedName = "suggested.zip",
                contentDisposition = "attachment; filename=\"disposition.pdf\"",
                finalUrl = "https://example.com/urlname.bin",
                mimeType = "application/pdf"
            )
        )
        assertEquals(
            "suggested.zip",
            DownloadUtils.chooseFileName(
                suggestedName = "suggested",
                contentDisposition = null,
                finalUrl = "https://example.com/urlname.bin",
                mimeType = "application/zip"
            )
        )
        assertEquals(
            "urlname.bin",
            DownloadUtils.chooseFileName(
                suggestedName = null,
                contentDisposition = null,
                finalUrl = "https://example.com/urlname.bin",
                mimeType = "application/octet-stream"
            )
        )
        assertEquals(
            "download.pdf",
            DownloadUtils.chooseFileName(null, null, "https://example.com/", "application/pdf")
        )
        assertEquals(
            "download.pdf",
            DownloadUtils.chooseFileName(null, null, "https://example.com/download.php", "application/pdf")
        )
        assertEquals(
            "manual.pdf",
            DownloadUtils.chooseFileName(null, "attachment; filename=manual.pdf", "https://example.com/", "application/pdf")
        )
        assertEquals("pdf", DownloadUtils.extensionForMime("application/pdf; charset=binary"))
    }

    @Test
    fun threadCountAndUniqueNames() {
        assertEquals(1, DownloadUtils.chooseThreadCount(-1L))
        assertEquals(1, DownloadUtils.chooseThreadCount(100L * 1024L))
        assertEquals(2, DownloadUtils.chooseThreadCount(1024L * 1024L))
        assertEquals(4, DownloadUtils.chooseThreadCount(4L * 1024L * 1024L))
        assertEquals(6, DownloadUtils.chooseThreadCount(50L * 1024L * 1024L))
        assertEquals(4, DownloadUtils.chooseThreadCount(50L * 1024L * 1024L, maxThreads = 4))

        val existing = setOf("a.zip", "a (1).zip")
        assertEquals("a.zip", DownloadUtils.uniqueDownloadName("a.zip") { false })
        assertEquals("a (2).zip", DownloadUtils.uniqueDownloadName("a.zip") { it in existing })
        assertEquals("noext (1)", DownloadUtils.uniqueDownloadName("noext") { it == "noext" })
    }

    @Test
    fun byteFormatting() {
        assertEquals("512 B", DownloadUtils.formatBytes(512L))
        assertEquals("1.00 KB", DownloadUtils.formatBytes(1024L))
        assertEquals("1.50 KB", DownloadUtils.formatBytes(1536L))
        assertEquals("10.0 MB", DownloadUtils.formatBytes(10L * 1024L * 1024L))
        assertEquals("1.00 MB/s", DownloadUtils.formatSpeed(1024L * 1024L))
        assertEquals("", DownloadUtils.formatSpeed(0L))
    }
}
