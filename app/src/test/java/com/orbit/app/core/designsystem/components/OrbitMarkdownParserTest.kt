package com.orbit.app.core.designsystem.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrbitMarkdownParserTest {

    @Test
    fun parsesHeadingsBulletsAndInlineFormatting() {
        val md = """
            ## Priorities
            - **Pay rent** before *5 PM*
            - Run `orbit-sync`
        """.trimIndent()

        val blocks = OrbitMarkdownParser.parseBlocks(md)
        assertEquals(3, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.Heading)
        assertTrue(blocks[1] is MarkdownBlock.Bullet)
        assertTrue(blocks[2] is MarkdownBlock.Bullet)

        val inline = OrbitMarkdownParser.parseInline("**Pay rent** before *5 PM*", Color.LightGray)
        assertEquals("Pay rent before 5 PM", inline.text)
        assertFalse(inline.text.contains("**"))
    }
}
