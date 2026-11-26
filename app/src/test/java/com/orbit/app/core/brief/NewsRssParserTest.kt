package com.orbit.app.core.brief

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsRssParserTest {

    @Test
    fun parsesItemsStripsHtmlAndAvoidsRepeatingHeadline() {
        val xml = """
            <rss><channel>
              <item>
                <title>Android 16 Released - TechCrunch</title>
                <link>https://example.com/a16</link>
                <pubDate>Thu, 26 Nov 2026 17:30:00 GMT</pubDate>
                <description>&lt;ol&gt;&lt;li&gt;Android 16 Released TechCrunch&lt;/li&gt;&lt;li&gt;New privacy sandboxing and adaptive UI arrive today.&lt;/li&gt;&lt;/ol&gt;</description>
                <source>TechCrunch</source>
              </item>
            </channel></rss>
        """.trimIndent()

        val items = NewsRssParser.parse(xml, "Tech", limit = 5)
        assertEquals(1, items.size)
        assertEquals("Android 16 Released", items[0].title)
        assertTrue(items[0].brief.contains("New privacy sandboxing"))
        assertFalse(items[0].brief.startsWith("Android 16 Released"))
        assertEquals("26 Nov • 17:30", items[0].publishedLabel)
        assertEquals("TechCrunch", items[0].source)
    }
}
