package com.ultra.blogger.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HtmlFormatterTest {

    @Test
    fun sanitizeUrl_allowsSafeSchemesAndBlocksJavascript() {
        assertEquals("https://example.com", HtmlFormatter.sanitizeUrl("  https://example.com  "))
        assertEquals("http://example.com/a", HtmlFormatter.sanitizeUrl("http://example.com/a"))
        assertNull(HtmlFormatter.sanitizeUrl("javascript:alert(1)"))
        assertNull(HtmlFormatter.sanitizeUrl("data:text/html,<script>alert(1)</script>"))
        assertNull(HtmlFormatter.sanitizeUrl("   "))
    }

    @Test
    fun escapeAttribute_escapesQuotesAndAngleBrackets() {
        val raw = "Foto \"Liburan\" <2026> & Laut"
        val escaped = HtmlFormatter.escapeAttribute(raw)
        assertEquals("Foto &quot;Liburan&quot; &lt;2026&gt; &amp; Laut", escaped)
    }

    @Test
    fun containsHtmlTags_ignoresMathExpressions() {
        assertFalse(HtmlFormatter.containsHtmlTags("jika nilai a < x atau y > b maka benar"))
        assertTrue(HtmlFormatter.containsHtmlTags("<p>Halo dunia</p>"))
        assertTrue(HtmlFormatter.containsHtmlTags("<!-- komentar -->"))
    }

    @Test
    fun plainTextToHtml_escapesRawTextAndConvertsMarkdown() {
        val html = HtmlFormatter.plainTextToHtml("Halo **dunia** & \"teman\"\n\n[Klik](https://example.com)")
        assertTrue(html.contains("<b>dunia</b>"))
        assertTrue(html.contains("&amp;"))
        assertTrue(html.contains("href=\"https://example.com\""))
        assertTrue(html.contains("rel=\"noopener noreferrer\""))
    }

    @Test
    fun prettyPrint_preservesPreAndScriptContent() {
        val raw = "<div><pre>line 1\n  line 2</pre><script>const a = 1 < 2;</script></div>"
        val formatted = HtmlFormatter.prettyPrint(raw)
        assertTrue(formatted.contains("line 1\n  line 2"))
        assertTrue(formatted.contains("const a = 1 < 2;"))
    }
}
