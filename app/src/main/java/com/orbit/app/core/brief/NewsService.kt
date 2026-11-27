package com.orbit.app.core.brief

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.parsers.DocumentBuilderFactory

enum class NewsRegion(val key: String, val label: String, val hl: String, val gl: String, val ceid: String) {
    IN("IN", "India", "en-IN", "IN", "IN:en"),
    GLOBAL("GLOBAL", "Global", "en-US", "US", "US:en"),
    US("US", "United States", "en-US", "US", "US:en"),
    GB("GB", "UK", "en-GB", "GB", "GB:en"),
    CA("CA", "Canada", "en-CA", "CA", "CA:en"),
    AU("AU", "Australia", "en-AU", "AU", "AU:en");

    companion object {
        fun fromKeys(keys: Set<String>): List<NewsRegion> {
            val matched = entries.filter { it.key in keys }
            return matched.ifEmpty { listOf(IN) }
        }
    }
}

enum class NewsTopic(val key: String, val label: String, private val pathSegment: String) {
    TOP("TOP", "Top Stories", "rss"),
    POLITICS("POLITICS", "Politics", "rss/search?q=politics"),
    TECHNOLOGY("TECHNOLOGY", "Tech", "rss/headlines/section/topic/TECHNOLOGY"),
    BUSINESS("BUSINESS", "Business", "rss/headlines/section/topic/BUSINESS"),
    SCIENCE("SCIENCE", "Science", "rss/headlines/section/topic/SCIENCE"),
    HEALTH("HEALTH", "Health", "rss/headlines/section/topic/HEALTH"),
    SPORTS("SPORTS", "Sports", "rss/headlines/section/topic/SPORTS"),
    ENTERTAINMENT("ENTERTAINMENT", "Entertainment", "rss/headlines/section/topic/ENTERTAINMENT"),
    WORLD("WORLD", "World", "rss/headlines/section/topic/WORLD");

    fun buildUrl(region: NewsRegion): String {
        val base = if (region == NewsRegion.GLOBAL && this == TOP) {
            "https://news.google.com/rss/headlines/section/topic/WORLD"
        } else {
            "https://news.google.com/$pathSegment"
        }
        val sep = if ('?' in base) "&" else "?"
        return "$base${sep}hl=${region.hl}&gl=${region.gl}&ceid=${region.ceid}"
    }

    companion object {
        fun fromKeys(keys: Set<String>): List<NewsTopic> {
            val matched = entries.filter { it.key in keys }
            return matched.ifEmpty { listOf(TOP) }
        }
    }
}

data class NewsArticle(
    val title: String,
    val brief: String,
    val source: String,
    val link: String,
    val topicLabel: String,
    val publishedLabel: String = ""
)

object NewsRssParser {

    private val liRegex = Regex("<li[^>]*>(.*?)</li>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    fun parse(xml: String, topicLabel: String, limit: Int): List<NewsArticle> {
        val articles = mutableListOf<NewsArticle>()
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(InputSource(StringReader(xml)))
        val items = doc.getElementsByTagName("item")

        for (i in 0 until items.length) {
            if (articles.size >= limit) break
            val element = items.item(i) as? Element ?: continue
            val title = element.tagText("title")
            val link = element.tagText("link")
            val description = element.tagText("description")
            val source = element.tagText("source")
            val pubDate = element.tagText("pubDate")

            if (title.isNotBlank() && link.isNotBlank()) {
                val cleanTitle = cleanHeadline(title, source)
                val brief = buildBrief(description, cleanTitle, source)
                val publishedLabel = formatPubDate(pubDate)
                articles.add(
                    NewsArticle(
                        title = cleanTitle,
                        brief = brief,
                        source = source.ifBlank { topicLabel },
                        link = link,
                        topicLabel = topicLabel,
                        publishedLabel = publishedLabel
                    )
                )
            }
        }
        return articles
    }

    private fun buildBrief(descriptionHtml: String, cleanTitle: String, source: String): String {
        val liMatches = liRegex.findAll(descriptionHtml).map { stripHtml(it.groupValues[1]) }.toList()
        if (liMatches.size > 1) {
            // Google News puts the main headline in the first <li>; subsequent <li> items have real context
            val extra = liMatches.drop(1)
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.startsWith(cleanTitle.take(24), ignoreCase = true) }
                .take(2)
            if (extra.isNotEmpty()) {
                return extra.joinToString(" • ")
            }
        }

        var stripped = stripHtml(descriptionHtml)
        if (stripped.startsWith(cleanTitle, ignoreCase = true)) {
            stripped = stripped.removePrefix(cleanTitle).trim()
        }
        if (source.isNotBlank() && stripped.equals(source, ignoreCase = true)) {
            stripped = ""
        }
        if (source.isNotBlank() && stripped.endsWith(source, ignoreCase = true)) {
            stripped = stripped.removeSuffix(source).trim()
        }

        return stripped.ifBlank {
            if (source.isNotBlank()) "Tap to read the full story on $source." else "Tap to read the full story."
        }
    }

    private fun formatPubDate(raw: String): String {
        if (raw.isBlank()) return ""
        // Example: "Thu, 26 Nov 2026 17:30:00 GMT" -> "26 Nov, 17:30"
        val parts = raw.split(" ")
        return if (parts.size >= 5) "${parts[1]} ${parts[2]} • ${parts[4].take(5)}" else ""
    }

    private fun Element.tagText(name: String): String =
        getElementsByTagName(name).item(0)?.textContent?.trim().orEmpty()

    private fun cleanHeadline(rawTitle: String, source: String): String {
        if (source.isBlank()) return rawTitle
        val suffix = " - $source"
        return if (rawTitle.endsWith(suffix)) rawTitle.removeSuffix(suffix).trim() else rawTitle
    }

    private fun stripHtml(html: String): String {
        return html
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}

@Singleton
class NewsService @Inject constructor() {

    private var cachedArticles: List<NewsArticle> = emptyList()
    private var lastCacheKey: String = ""
    private var lastFetchedAtMs: Long = 0L

    suspend fun fetchNews(
        topicKeys: Set<String>,
        regionKeys: Set<String>,
        maxCount: Int,
        forceRefresh: Boolean = false
    ): Result<List<NewsArticle>> =
        withContext(Dispatchers.IO) {
            val cacheKey = "${topicKeys.sorted().joinToString(",")}|${regionKeys.sorted().joinToString(",")}|$maxCount"
            val now = System.currentTimeMillis()
            if (!forceRefresh && cachedArticles.isNotEmpty() && cacheKey == lastCacheKey && (now - lastFetchedAtMs) < CACHE_TTL_MS) {
                return@withContext Result.success(cachedArticles)
            }
            runCatching {
                val topics = NewsTopic.fromKeys(topicKeys)
                val regions = NewsRegion.fromKeys(regionKeys)
                val feeds = regions.flatMap { region -> topics.map { topic -> region to topic } }
                val perFeed = ((maxCount + feeds.size - 1) / feeds.size).coerceAtLeast(2)

                val feedResults = coroutineScope {
                    feeds.map { (region, topic) ->
                        async {
                            val xml = fetchUrl(topic.buildUrl(region)) ?: return@async emptyList()
                            val label = if (regions.size > 1) "${topic.label} • ${region.key}" else topic.label
                            runCatching {
                                NewsRssParser.parse(xml, label, perFeed)
                            }.getOrDefault(emptyList())
                        }
                    }.awaitAll()
                }

                val collected = mutableListOf<NewsArticle>()
                val seenLinks = mutableSetOf<String>()
                for (items in feedResults) {
                    for (item in items) {
                        if (seenLinks.add(item.link)) {
                            collected.add(item)
                        }
                    }
                }
                if (collected.isEmpty()) error("Unable to load news feeds")
                val result = collected.take(maxCount)
                cachedArticles = result
                lastCacheKey = cacheKey
                lastFetchedAtMs = System.currentTimeMillis()
                result
            }
        }

    private companion object {
        const val CACHE_TTL_MS = 10L * 60_000L
    }

    private fun fetchUrl(urlStr: String): String? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", "OrbitAndroid/1.0")
        }
        if (conn.responseCode in 200..299) {
            conn.inputStream.bufferedReader().readText()
        } else {
            null
        }
    }.getOrNull()
}
