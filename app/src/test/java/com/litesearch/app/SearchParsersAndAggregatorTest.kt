package com.litesearch.app

import com.litesearch.app.data.AppUpdater
import com.litesearch.app.data.CustomWebEngine
import com.litesearch.app.data.ResultAggregator
import com.litesearch.app.data.SearchProvider
import com.litesearch.app.data.SearchResult
import com.litesearch.app.data.SearchTarget
import com.litesearch.app.data.WebSearchEngine
import com.litesearch.app.mcp.SearchAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchParsersAndAggregatorTest {

    @Test
    fun parseExaRealFormat() {
        val sample = """
Title: Get started with Jetpack Compose | Android Developers
URL: https://developer.android.com/develop/ui/compose/documentation?authuser=1
Published: N/A
Author: N/A
Highlights:
# Get started with Jetpack Compose

- On this page
Jetpack Compose is the modern toolkit for building Android UI, simplifying the development of apps that adapt to any display size.
---
Title: Compose Multiplatform
URL: https://kotlinlang.org/compose-multiplatform/
Published: 2026-04-12T00:00:00Z
Author: JetBrains
Highlights:
Build beautiful UIs across Android, iOS, Desktop, and Web with Kotlin.
        """.trimIndent()

        val items = SearchAdapters.parseExa(sample)
        assertEquals(2, items.size)
        assertEquals("Get started with Jetpack Compose | Android Developers", items[0].title)
        assertEquals("https://developer.android.com/develop/ui/compose/documentation?authuser=1", items[0].url)
        assertTrue(items[0].snippet.contains("modern toolkit"))
        assertEquals("2026-04-12", items[1].publishedDate)
    }

    @Test
    fun parseAnySearchRealFormat() {
        val sample = """
## Search Results (2 results, 1056ms)

### 1. Jetpack Compose UI App Development Toolkit
- **URL**: https://developer.android.com/compose
- Jetpack Compose is Android's recommended modern toolkit for building native UI.

### 2. Basics of Jetpack Compose in Android
- **URL**: https://www.geeksforgeeks.org/android/basics-of-jetpack-compose-in-android/
- **Published**: 2025-07-23T00:00:00Z
- Jetpack Compose is a modern UI toolkit that is designed to simplify UI development in Android.

```yaml
request_id: 0ab6ab5ca650401baf3a7b585962b675
```
        """.trimIndent()

        val items = SearchAdapters.parseAnySearch(sample)
        assertEquals(2, items.size)
        assertEquals("Jetpack Compose UI App Development Toolkit", items[0].title)
        assertEquals("https://developer.android.com/compose", items[0].url)
        assertEquals("2025-07-23", items[1].publishedDate)
        assertTrue(!items[1].snippet.contains("request_id"))
    }

    @Test
    fun aggregateDeduplicatesAndBoostsConsensus() {
        val exaBadge = SearchProvider.EXA.toSourceBadge()
        val anyBadge = SearchProvider.ANYSEARCH.toSourceBadge()

        val exaResults = listOf(
            SearchResult("Only Exa", "https://example.com/only-exa", "Short", exaBadge, rank = 0),
            SearchResult("Shared Docs", "https://www.developer.android.com/compose?utm_source=exa", "Detailed snippet about Compose", exaBadge, rank = 1)
        )
        val anySearchResults = listOf(
            SearchResult("Only AnySearch", "https://example.com/only-any", "Snippet", anyBadge, rank = 0),
            SearchResult("Shared Docs Full Title", "https://developer.android.com/compose/", "Short", anyBadge, "2026-01-05", rank = 1)
        )

        val merged = ResultAggregator.aggregate(
            mapOf(
                exaBadge.id to exaResults,
                anyBadge.id to anySearchResults
            )
        )

        assertEquals(3, merged.size)
        assertEquals("developer.android.com/compose", merged[0].canonicalUrl)
        assertEquals(listOf(exaBadge, anyBadge), merged[0].sources)
        assertEquals("Shared Docs Full Title", merged[0].title)
        assertEquals("Detailed snippet about Compose", merged[0].snippet)
        assertEquals("2026-01-05", merged[0].publishedDate)
    }

    @Test
    fun webAndCustomEnginesBuildUrlsAndTargetsRoundTrip() {
        assertEquals("https://www.baidu.com/s?wd=LiteSearch+%E6%B5%8B%E8%AF%95", WebSearchEngine.BAIDU.buildSearchUrl("LiteSearch 测试"))
        assertEquals("https://www.google.com/search?q=kotlin+compose", WebSearchEngine.GOOGLE.buildSearchUrl("kotlin compose"))
        assertEquals("https://www.bing.com/search?q=mcp+search", WebSearchEngine.BING.buildSearchUrl("mcp search"))

        val customPlaceholder = CustomWebEngine("ddg", "DuckDuckGo", "https://duckduckgo.com/?q=%s")
        assertEquals("https://duckduckgo.com/?q=hello+world", customPlaceholder.buildSearchUrl("hello world"))

        val customPrefix = CustomWebEngine("gh", "GitHub", "https://github.com/search?q=")
        assertEquals("https://github.com/search?q=litesearch", customPrefix.buildSearchUrl("litesearch"))

        assertEquals(SearchTarget.BuiltInWeb(WebSearchEngine.GOOGLE), SearchTarget.fromKey("web:google"))
        assertEquals(SearchTarget.CustomMcp("abc123"), SearchTarget.fromKey("cmcp:abc123"))
        assertEquals(SearchTarget.CustomWeb("xyz789"), SearchTarget.fromKey("cweb:xyz789"))
    }

    @Test
    fun updaterVersionComparisonAndMirrors() {
        assertTrue(AppUpdater.compareVersions("v1.0.7", "1.0.6") > 0)
        assertTrue(AppUpdater.compareVersions("1.1.0", "1.0.9") > 0)
        assertEquals(0, AppUpdater.compareVersions("v1.0.7", "1.0.7"))
        assertTrue(AppUpdater.compareVersions("1.0.5", "1.0.6") < 0)

        assertEquals(
            "1.0.7",
            AppUpdater.parseVersionNameFromGradle("versionCode = 8\nversionName = \"1.0.7\"")
        )
        assertTrue(AppUpdater.DOWNLOAD_MIRRORS.size >= 7)
        assertEquals(
            "https://gh-proxy.com/https://github.com/a/b.apk",
            AppUpdater.DOWNLOAD_MIRRORS[1].wrapUrl("https://github.com/a/b.apk")
        )
    }
}
