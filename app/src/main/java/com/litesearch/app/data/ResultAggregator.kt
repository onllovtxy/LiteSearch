package com.litesearch.app.data

import java.net.URI
import java.util.Locale

object ResultAggregator {

    private val TRACKING_PARAMS = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "fbclid", "gclid", "mc_cid", "mc_eid", "ref", "authuser", "spm", "from"
    )

    fun normalizeUrl(rawUrl: String): String {
        return runCatching {
            val uri = URI(rawUrl.trim())
            val host = (uri.host ?: return rawUrl.trim().lowercase(Locale.ROOT))
                .lowercase(Locale.ROOT)
                .removePrefix("www.")
            val path = (uri.rawPath ?: "").trimEnd('/')
            val query = uri.rawQuery
                ?.split("&")
                ?.filter { pair ->
                    val key = pair.substringBefore("=").lowercase(Locale.ROOT)
                    key.isNotEmpty() && key !in TRACKING_PARAMS && !key.startsWith("utm_")
                }
                ?.sorted()
                ?.joinToString("&")
                .orEmpty()

            buildString {
                append(host)
                append(path)
                if (query.isNotEmpty()) {
                    append("?")
                    append(query)
                }
            }
        }.getOrElse {
            rawUrl.trim()
                .lowercase(Locale.ROOT)
                .removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
                .trimEnd('/')
        }
    }

    fun extractHost(rawUrl: String): String {
        return runCatching {
            (URI(rawUrl.trim()).host ?: rawUrl)
                .lowercase(Locale.ROOT)
                .removePrefix("www.")
        }.getOrElse { rawUrl }
    }

    /**
     * Merges results across providers by canonical URL and ranks them using
     * Reciprocal Rank Fusion (RRF), naturally boosting pages confirmed by multiple MCP engines.
     */
    fun aggregate(
        resultsByProvider: Map<SearchProvider, List<SearchResult>>,
        filterProvider: SearchProvider? = null
    ): List<MergedSearchResult> {
        if (filterProvider != null) {
            val singleList = resultsByProvider[filterProvider].orEmpty()
            return singleList.mapIndexed { index, item ->
                MergedSearchResult(
                    canonicalUrl = normalizeUrl(item.url),
                    title = item.title,
                    url = item.url,
                    host = extractHost(item.url),
                    snippet = item.snippet,
                    publishedDate = item.publishedDate,
                    sources = listOf(item.provider),
                    score = 1.0 / (20.0 + index)
                )
            }
        }

        data class Bucket(
            val canonicalUrl: String,
            var bestUrl: String,
            var bestTitle: String,
            var bestSnippet: String,
            var publishedDate: String?,
            val sources: LinkedHashSet<SearchProvider>,
            var score: Double
        )

        val buckets = LinkedHashMap<String, Bucket>()
        for ((provider, items) in resultsByProvider) {
            items.forEachIndexed { index, item ->
                val canonical = normalizeUrl(item.url)
                val rrfDelta = 1.0 / (20.0 + index)
                val existing = buckets[canonical]
                if (existing == null) {
                    buckets[canonical] = Bucket(
                        canonicalUrl = canonical,
                        bestUrl = item.url,
                        bestTitle = item.title,
                        bestSnippet = item.snippet,
                        publishedDate = item.publishedDate,
                        sources = linkedSetOf(provider),
                        score = rrfDelta
                    )
                } else {
                    if (existing.sources.add(provider)) {
                        existing.score += rrfDelta
                    }
                    if (item.title.length > existing.bestTitle.length && !item.title.startsWith("http")) {
                        existing.bestTitle = item.title
                    }
                    if (item.snippet.length > existing.bestSnippet.length) {
                        existing.bestSnippet = item.snippet
                    }
                    if (existing.publishedDate == null && item.publishedDate != null) {
                        existing.publishedDate = item.publishedDate
                    }
                    // Prefer cleaner URL without authuser/tracking query
                    if (item.url.length < existing.bestUrl.length) {
                        existing.bestUrl = item.url
                    }
                }
            }
        }

        return buckets.values
            .sortedWith(
                compareByDescending<Bucket> { it.score }
                    .thenByDescending { it.sources.size }
                    .thenByDescending { it.bestSnippet.length }
            )
            .map { b ->
                MergedSearchResult(
                    canonicalUrl = b.canonicalUrl,
                    title = b.bestTitle,
                    url = b.bestUrl,
                    host = extractHost(b.bestUrl),
                    snippet = b.bestSnippet,
                    publishedDate = b.publishedDate,
                    sources = b.sources.toList(),
                    score = b.score
                )
            }
    }
}
