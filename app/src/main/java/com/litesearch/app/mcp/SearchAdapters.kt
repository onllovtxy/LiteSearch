package com.litesearch.app.mcp

import com.litesearch.app.data.CustomMcpEngine
import com.litesearch.app.data.ProviderConfig
import com.litesearch.app.data.SearchProvider
import com.litesearch.app.data.SearchResult
import com.litesearch.app.data.SourceBadge
import org.json.JSONArray
import org.json.JSONObject

class ProviderKeyRequiredException(message: String) : Exception(message)

object SearchAdapters {

    suspend fun search(
        config: ProviderConfig,
        query: String,
        maxResults: Int = 8
    ): List<SearchResult> {
        val headers = config.provider.buildAuthHeaders(config.apiKey)
        val (toolName, args) = buildToolRequest(config.provider, query, maxResults)
        val callResult = McpHttpClient.callTool(
            endpointUrl = config.endpointUrl,
            toolName = toolName,
            arguments = args,
            extraHeaders = headers
        )

        val text = callResult.text.trim()
        if (isKeylessBlockedMessage(text)) {
            throw ProviderKeyRequiredException("需 Key")
        }
        if (callResult.isError) {
            throw McpException(text.take(120).ifEmpty { "失败" })
        }
        if (text.isEmpty()) return emptyList()

        val badge = config.provider.toSourceBadge()
        return when (config.provider) {
            SearchProvider.EXA -> parseExa(text, badge)
            SearchProvider.FIRECRAWL -> parseFirecrawl(text, badge)
            SearchProvider.ANYSEARCH -> parseAnySearch(text, badge)
            SearchProvider.KEENABLE -> parseKeenable(text, badge)
        }
    }

    suspend fun searchCustomMcp(
        engine: CustomMcpEngine,
        query: String,
        maxResults: Int = 8
    ): List<SearchResult> {
        val callResult = McpHttpClient.callCustomSearchTool(
            endpointUrl = engine.endpointUrl,
            preferredToolName = engine.toolName,
            query = query,
            maxResults = maxResults,
            extraHeaders = engine.buildAuthHeaders()
        )
        val text = callResult.text.trim()
        if (isKeylessBlockedMessage(text)) {
            throw ProviderKeyRequiredException("需 Key")
        }
        if (callResult.isError) {
            throw McpException(text.take(120).ifEmpty { "失败" })
        }
        if (text.isEmpty()) return emptyList()

        val badge = SourceBadge(id = "cmcp:${engine.id}", label = engine.name, builtInProvider = null)
        return parseUniversal(text, badge)
    }

    private fun buildToolRequest(
        provider: SearchProvider,
        query: String,
        maxResults: Int
    ): Pair<String, JSONObject> = when (provider) {
        SearchProvider.EXA -> "web_search_exa" to JSONObject().apply {
            put("query", query)
            put("numResults", maxResults)
            put("objective", "Find the most relevant, authoritative web pages and concise summaries for: $query")
        }
        SearchProvider.FIRECRAWL -> "firecrawl_search" to JSONObject().apply {
            put("query", query)
            put("limit", maxResults)
            put("lane", "instant")
            put("objective", "Search relevant web pages and concise snippets for the user query.")
        }
        SearchProvider.ANYSEARCH -> "search" to JSONObject().apply {
            put("query", query)
            put("max_results", maxResults.coerceAtMost(10))
        }
        SearchProvider.KEENABLE -> "search_web_pages" to JSONObject().apply {
            put("query", query)
            put("max_results", maxResults)
            put("output_format", "json")
            put("snippet_max_length", 360)
            put("objective", "Return authoritative and directly relevant web pages answering the user query.")
        }
    }

    private fun isKeylessBlockedMessage(text: String): Boolean {
        return text.contains("Anonymous keyless access is unavailable", ignoreCase = true) ||
            text.contains("API key is required", ignoreCase = true) ||
            text.contains("Create an API key at", ignoreCase = true)
    }

    internal fun parseUniversal(raw: String, source: SourceBadge): List<SearchResult> {
        val fromJson = parseGenericJsonResults(raw, source)
        if (fromJson.isNotEmpty()) return fromJson
        val fromExa = parseExa(raw, source)
        if (fromExa.isNotEmpty()) return fromExa
        val fromMd = parseMarkdownResults(raw, source)
        if (fromMd.isNotEmpty()) return fromMd
        // Last resort: extract bare markdown links [title](https://...)
        val linkRegex = Regex("\\[([^\\]]{2,140})]\\((https?://[^\\s\\)]+)\\)")
        return linkRegex.findAll(raw).take(12).mapIndexed { idx, m ->
            SearchResult(
                title = cleanTitle(m.groupValues[1]),
                url = m.groupValues[2],
                snippet = "",
                source = source,
                rank = idx
            )
        }.toList()
    }

    internal fun parseExa(raw: String, source: SourceBadge = SearchProvider.EXA.toSourceBadge()): List<SearchResult> {
        if (raw.trimStart().startsWith("{") || raw.trimStart().startsWith("[")) {
            val fromJson = parseGenericJsonResults(raw, source)
            if (fromJson.isNotEmpty()) return fromJson
        }

        val blocks = raw.split(Regex("(?m)^---\\s*$"))
            .flatMap { block -> block.split(Regex("(?m)(?=^Title:\\s)")) }
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val results = mutableListOf<SearchResult>()
        for (block in blocks) {
            var title = ""
            var url = ""
            var published: String? = null
            val snippetLines = mutableListOf<String>()
            var inHighlights = false

            for (line in block.lines()) {
                val trimmed = line.trim()
                when {
                    !inHighlights && trimmed.startsWith("Title:", ignoreCase = true) -> {
                        title = trimmed.substringAfter(":").trim()
                    }
                    !inHighlights && trimmed.startsWith("URL:", ignoreCase = true) -> {
                        url = trimmed.substringAfter(":").trim()
                    }
                    !inHighlights && trimmed.startsWith("Published:", ignoreCase = true) -> {
                        val value = trimmed.substringAfter(":").trim()
                        if (value.isNotEmpty() && !value.equals("N/A", ignoreCase = true) && !value.equals("null", ignoreCase = true)) {
                            published = formatShortDate(value)
                        }
                    }
                    !inHighlights && trimmed.startsWith("Author:", ignoreCase = true) -> Unit
                    !inHighlights && (trimmed.startsWith("Highlights:", ignoreCase = true) || trimmed.startsWith("Text:", ignoreCase = true)) -> {
                        inHighlights = true
                        val inlineText = trimmed.substringAfter(":").trim()
                        if (inlineText.isNotEmpty()) snippetLines.add(inlineText)
                    }
                    inHighlights -> snippetLines.add(line)
                }
            }

            if (url.startsWith("http://") || url.startsWith("https://")) {
                results.add(
                    SearchResult(
                        title = cleanTitle(title.ifEmpty { url }),
                        url = url,
                        snippet = cleanSnippet(snippetLines.joinToString("\n")),
                        source = source,
                        publishedDate = published,
                        rank = results.size
                    )
                )
            }
        }
        return results
    }

    internal fun parseFirecrawl(raw: String, source: SourceBadge = SearchProvider.FIRECRAWL.toSourceBadge()): List<SearchResult> {
        val fromJson = parseGenericJsonResults(raw, source)
        if (fromJson.isNotEmpty()) return fromJson
        return parseMarkdownResults(raw, source)
    }

    internal fun parseAnySearch(raw: String, source: SourceBadge = SearchProvider.ANYSEARCH.toSourceBadge()): List<SearchResult> {
        if (raw.trimStart().startsWith("{") || raw.trimStart().startsWith("[")) {
            val fromJson = parseGenericJsonResults(raw, source)
            if (fromJson.isNotEmpty()) return fromJson
        }
        return parseMarkdownResults(raw, source)
    }

    internal fun parseKeenable(raw: String, source: SourceBadge = SearchProvider.KEENABLE.toSourceBadge()): List<SearchResult> {
        val fromJson = parseGenericJsonResults(raw, source)
        if (fromJson.isNotEmpty()) return fromJson
        return parseMarkdownResults(raw, source)
    }

    private fun parseGenericJsonResults(raw: String, source: SourceBadge): List<SearchResult> {
        val trimmed = raw.trim()
        val array = runCatching {
            when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> {
                    val root = JSONObject(trimmed)
                    val dataObj = root.optJSONObject("data")
                    dataObj?.optJSONArray("web")
                        ?: dataObj?.optJSONArray("results")
                        ?: root.optJSONArray("web")
                        ?: root.optJSONArray("results")
                        ?: root.optJSONArray("data")
                        ?: root.optJSONArray("items")
                }
                else -> null
            }
        }.getOrNull() ?: return emptyList()

        val results = mutableListOf<SearchResult>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val url = obj.optString("url")
                .ifBlank { obj.optString("link") }
                .trim()
            if (!url.startsWith("http://") && !url.startsWith("https://")) continue

            val title = obj.optString("title")
                .ifBlank { obj.optString("name") }
                .ifBlank { url }
            val snippet = obj.optString("snippet")
                .ifBlank { obj.optString("description") }
                .ifBlank { obj.optString("text") }
                .ifBlank { obj.optString("markdown") }
            val published = obj.optString("published_date")
                .ifBlank { obj.optString("publishedDate") }
                .ifBlank { obj.optString("published") }
                .ifBlank { obj.optString("date") }
                .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                ?.let(::formatShortDate)

            results.add(
                SearchResult(
                    title = cleanTitle(title),
                    url = url,
                    snippet = cleanSnippet(snippet),
                    source = source,
                    publishedDate = published,
                    rank = results.size
                )
            )
        }
        return results
    }

    private fun parseMarkdownResults(raw: String, source: SourceBadge): List<SearchResult> {
        val cleanedRaw = raw.replace(Regex("```[a-zA-Z]*\\s*[\\s\\S]*?```"), "").trim()
        val sections = cleanedRaw.split(Regex("(?m)(?=^###\\s+\\d+\\.)"))
            .map { it.trim() }
            .filter { it.startsWith("###") }

        val results = mutableListOf<SearchResult>()
        for (section in sections) {
            val lines = section.lines()
            val header = lines.firstOrNull().orEmpty()
            val title = header.replaceFirst(Regex("^###\\s*\\d+\\.\\s*"), "").trim()
            var url = ""
            var published: String? = null
            val snippetParts = mutableListOf<String>()

            for (line in lines.drop(1)) {
                val t = line.trim()
                if (t.isEmpty()) continue
                when {
                    t.matches(Regex("^-?\\s*\\*\\*URL\\*\\*\\s*:.*", RegexOption.IGNORE_CASE)) ||
                        t.startsWith("URL:", ignoreCase = true) -> {
                        url = extractUrlFromLine(t)
                    }
                    t.matches(Regex("^-?\\s*\\*\\*Published\\*\\*\\s*:.*", RegexOption.IGNORE_CASE)) ||
                        t.startsWith("Published:", ignoreCase = true) -> {
                        val rawDate = t.substringAfter(":").replace("**", "").trim()
                        if (rawDate.isNotEmpty() && !rawDate.equals("N/A", ignoreCase = true)) {
                            published = formatShortDate(rawDate)
                        }
                    }
                    else -> {
                        val strippedBullet = t.removePrefix("- ").removePrefix("* ").trim()
                        if (strippedBullet.isNotEmpty()) snippetParts.add(strippedBullet)
                    }
                }
            }

            if (url.startsWith("http://") || url.startsWith("https://")) {
                results.add(
                    SearchResult(
                        title = cleanTitle(title.ifEmpty { url }),
                        url = url,
                        snippet = cleanSnippet(snippetParts.joinToString(" ")),
                        source = source,
                        publishedDate = published,
                        rank = results.size
                    )
                )
            }
        }
        return results
    }

    private fun extractUrlFromLine(line: String): String {
        val urlRegex = Regex("https?://[^\\s\\)\\]>\"']+")
        return urlRegex.find(line)?.value?.trimEnd('.', ',', ';') ?: ""
    }

    internal fun cleanTitle(raw: String): String {
        return raw
            .replace("\u00A0", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    internal fun cleanSnippet(raw: String, maxChars: Int = 260): String {
        if (raw.isBlank()) return ""
        var text = raw.replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
        val usefulLines = text.lines()
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() &&
                    !line.startsWith("![") &&
                    !line.startsWith("#") &&
                    !(line.startsWith("- ") && line.length < 35 && !line.contains(".") && !line.contains("。"))
            }
        text = (if (usefulLines.isNotEmpty()) usefulLines else text.lines().map { it.trim() })
            .joinToString(" ")
            .replace(Regex("^#+\\s*"), "")
            .replace(Regex("[*_`~]+"), "")
            .replace("\u00A0", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        return if (text.length > maxChars) {
            text.take(maxChars - 1).trimEnd() + "…"
        } else {
            text
        }
    }

    private fun formatShortDate(raw: String): String {
        val isoMatch = Regex("(\\d{4}-\\d{2}-\\d{2})").find(raw)
        return isoMatch?.groupValues?.get(1) ?: raw.take(16)
    }
}
