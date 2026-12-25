package com.litesearch.app

import com.litesearch.app.data.ResultAggregator
import com.litesearch.app.data.SearchProvider
import com.litesearch.app.data.SearchResult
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
        val exaResults = listOf(
            SearchResult("Only Exa", "https://example.com/only-exa", "Short", SearchProvider.EXA, rank = 0),
            SearchResult("Shared Docs", "https://www.developer.android.com/compose?utm_source=exa", "Detailed snippet about Compose", SearchProvider.EXA, rank = 1)
        )
        val anySearchResults = listOf(
            SearchResult("Only AnySearch", "https://example.com/only-any", "Snippet", SearchProvider.ANYSEARCH, rank = 0),
            SearchResult("Shared Docs Full Title", "https://developer.android.com/compose/", "Short", SearchProvider.ANYSEARCH, "2026-01-05", rank = 1)
        )

        val merged = ResultAggregator.aggregate(
            mapOf(
                SearchProvider.EXA to exaResults,
                SearchProvider.ANYSEARCH to anySearchResults
            )
        )

        assertEquals(3, merged.size)
        // Consensus result ranked first with both sources
        assertEquals("developer.android.com/compose", merged[0].canonicalUrl)
        assertEquals(listOf(SearchProvider.EXA, SearchProvider.ANYSEARCH), merged[0].sources)
        assertEquals("Shared Docs Full Title", merged[0].title)
        assertEquals("Detailed snippet about Compose", merged[0].snippet)
        assertEquals("2026-01-05", merged[0].publishedDate)
    }

    @Test
    fun webEnginesBuildEncodedUrls() {
        assertEquals("https://www.baidu.com/s?wd=LiteSearch+%E6%B5%8B%E8%AF%95", WebSearchEngine.BAIDU.buildSearchUrl("LiteSearch 测试"))
        assertEquals("https://www.google.com/search?q=kotlin+compose", WebSearchEngine.GOOGLE.buildSearchUrl("kotlin compose"))
        assertEquals("https://www.bing.com/search?q=mcp+search", WebSearchEngine.BING.buildSearchUrl("mcp search"))
    }
}
