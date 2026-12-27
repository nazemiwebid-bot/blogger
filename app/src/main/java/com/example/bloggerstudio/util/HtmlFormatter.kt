package com.example.bloggerstudio.util

object HtmlFormatter {
    private val voidTags = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr"
    )
    private val blockTags = setOf(
        "html", "head", "body", "div", "section", "article", "header", "footer",
        "main", "nav", "aside", "p", "h1", "h2", "h3", "h4", "h5", "h6",
        "ul", "ol", "li", "table", "thead", "tbody", "tfoot", "tr", "td", "th",
        "blockquote", "pre", "figure", "figcaption", "form"
    )
    private val tokenRegex = Regex("(<!--.*?-->|</?[^>]+>|[^<]+)", setOf(RegexOption.DOT_MATCHES_ALL))

    fun prettyPrint(rawHtml: String): String {
        if (rawHtml.isBlank()) return ""
        val sb = StringBuilder()
        var indent = 0
        var insidePre = false

        tokenRegex.findAll(rawHtml).forEach { match ->
            val token = match.value
            if (token.startsWith("<!--")) {
                appendIndent(sb, indent)
                sb.append(token.trim()).append('
')
            } else if (token.startsWith("</")) {
                val tagName = token.removePrefix("</").substringBefore('>').substringBefore(' ').trim().lowercase()
                if (tagName == "pre") insidePre = false
                if (tagName in blockTags) {
                    indent = (indent - 1).coerceAtLeast(0)
                    if (!insidePre) appendIndent(sb, indent)
                    sb.append(token.trim()).append('
')
                } else {
                    sb.append(token.trim())
                }
            } else if (token.startsWith("<")) {
                val clean = token.removePrefix("<").substringBefore('>').trim()
                val tagName = clean.substringBefore(' ').removeSuffix("/").lowercase()
                val selfClosing = token.trimEnd().endsWith("/>") || tagName in voidTags
                if (tagName in blockTags && !insidePre) {
                    appendIndent(sb, indent)
                    sb.append(token.trim()).append('
')
                    if (!selfClosing) indent++
                    if (tagName == "pre") insidePre = true
                } else if (tagName == "br" && !insidePre) {
                    sb.append(token.trim()).append('
')
                } else {
                    sb.append(token)
                }
            } else {
                if (insidePre) {
                    sb.append(token)
                } else {
                    val trimmed = token.trim()
                    if (trimmed.isNotEmpty()) {
                        appendIndent(sb, indent)
                        sb.append(trimmed).append('
')
                    }
                }
            }
        }
        return sb.toString().trim()
    }

    private fun appendIndent(sb: StringBuilder, level: Int) {
        repeat(level.coerceAtLeast(0)) {
            sb.append("  ")
        }
    }
}
