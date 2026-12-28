package com.litesearch.app.browser

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.Locale

private val HTTP_SCHEME = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")
private val IPV4 = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
private val OTHER_SCHEMES = listOf(
    "intent:", "mailto:", "tel:", "sms:", "market:", "ftp:", "file:", "javascript:", "data:", "blob:"
)

object BrowserUtils {

    /**
     * Turns raw address-bar input into a loadable URL.
     * Full URLs are kept as-is, bare hosts/IPs/localhost get https://, and
     * everything else is sent to [searchUrlBuilder].
     */
    fun resolveAddressInput(raw: String, searchUrlBuilder: (String) -> String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.ROOT)
        if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("about:")) {
            return trimmed
        }
        if (HTTP_SCHEME.containsMatchIn(trimmed) || OTHER_SCHEMES.any { lower.startsWith(it) }) {
            return trimmed
        }
        return if (looksLikeUrl(trimmed)) "https://$trimmed" else searchUrlBuilder(trimmed)
    }

    fun looksLikeUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return true
        }
        if (HTTP_SCHEME.containsMatchIn(trimmed)) return true
        val authority = trimmed.substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@')
        val host = if (authority.startsWith("[")) {
            authority.substringBefore("]") + "]"
        } else {
            authority.substringBefore(':')
        }
        if (host.equals("localhost", ignoreCase = true)) return true
        if (IPV4.matches(host)) return true
        return host.contains('.') && !host.startsWith('.') && !host.endsWith('.') && !host.contains("..")
    }

    fun isHttpOrHttps(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.ROOT)
        return lower.startsWith("http://") || lower.startsWith("https://")
    }

    fun isAboutBlank(url: String): Boolean = url.trim().equals("about:blank", ignoreCase = true)

    /** Opens non-web schemes (mailto:, tel:, intent:, ...) or a URL with the system handler. */
    fun openExternal(context: Context, url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        return runCatching {
            val intent = if (trimmed.startsWith("intent:", ignoreCase = true)) {
                Intent.parseUri(trimmed, Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
