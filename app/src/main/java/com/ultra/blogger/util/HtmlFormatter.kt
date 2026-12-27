package com.ultra.blogger.util

import android.text.Html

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
    private val htmlTagDetectRegex = Regex("<[a-zA-Z!/][^>]*>")
    private val paragraphSplitRegex = Regex("\\r?\\n\\s*\\r?\\n")
    private val mdImageRegex = Regex("!\\[([^\\]]*)]\\(([^)\\s]+)\\)")
    private val mdLinkRegex = Regex("\\[([^\\]]+)]\\(([^)\\s]+)\\)")
    private val mdBoldRegex = Regex("\\*\\*(.+?)\\*\\*")
    private val mdItalicRegex = Regex("(?<!\\*)\\*(?!\\*)(.+?)(?<!\\*)\\*(?!\\*)")

    fun containsHtmlTags(text: String): Boolean {
        return htmlTagDetectRegex.containsMatchIn(text)
    }

    /**
     * Mengubah teks dari Mode Penulis (teks biasa / Markdown ringan) menjadi HTML rapi.
     * Jika teks sudah mengandung tag HTML, format ulang saja tanpa membungkus ganda.
     */
    fun plainTextToHtml(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ""
        if (containsHtmlTags(trimmed)) {
            return prettyPrint(trimmed)
        }
        return paragraphSplitRegex.split(trimmed)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n\n") { block ->
                val lines = block.replace("\r\n", "\n").lines().map { it.trimEnd() }
                when {
                    lines.size == 1 && lines[0].startsWith("### ") ->
                        "<h3>${applyInlineMarkdown(lines[0].removePrefix("### ").trim())}</h3>"
                    lines.size == 1 && lines[0].startsWith("## ") ->
                        "<h2>${applyInlineMarkdown(lines[0].removePrefix("## ").trim())}</h2>"
                    lines.size == 1 && lines[0].startsWith("# ") ->
                        "<h2>${applyInlineMarkdown(lines[0].removePrefix("# ").trim())}</h2>"
                    lines.all { it.startsWith("> ") || it == ">" } -> {
                        val quoteBody = lines.joinToString("<br />\n") {
                            applyInlineMarkdown(it.removePrefix(">").trim())
                        }
                        "<blockquote>$quoteBody</blockquote>"
                    }
                    lines.all { it.startsWith("- ") || it.startsWith("* ") } -> {
                        val items = lines.joinToString("\n") {
                            "  <li>${applyInlineMarkdown(it.drop(2).trim())}</li>"
                        }
                        "<ul>\n$items\n</ul>"
                    }
                    else -> {
                        val body = lines.joinToString("<br />\n") { line ->
                            applyInlineMarkdown(line)
                        }
                        "<p>$body</p>"
                    }
                }
            }
    }

    private fun applyInlineMarkdown(line: String): String {
        var result = line
        result = mdImageRegex.replace(result) { match ->
            val alt = match.groupValues[1]
            val url = match.groupValues[2]
            "<img src=\"$url\" alt=\"$alt\" style=\"max-width:100%;\" />"
        }
        result = mdLinkRegex.replace(result) { match ->
            val label = match.groupValues[1]
            val url = match.groupValues[2]
            "<a href=\"$url\" target=\"_blank\">$label</a>"
        }
        result = mdBoldRegex.replace(result) { match ->
            "<b>${match.groupValues[1]}</b>"
        }
        result = mdItalicRegex.replace(result) { match ->
            "<i>${match.groupValues[1]}</i>"
        }
        return result
    }

    /**
     * Mengubah HTML menjadi teks biasa yang nyaman dibaca di Mode Penulis.
     */
    fun htmlToReadableText(html: String): String {
        if (html.isBlank()) return ""
        return Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT)
            .toString()
            .replace('\u00A0', ' ')
            .trim()
    }

    fun prettyPrint(rawHtml: String): String {
        if (rawHtml.isBlank()) return ""
        val sb = StringBuilder()
        var indent = 0
        var insidePre = false

        tokenRegex.findAll(rawHtml).forEach { match ->
            val token = match.value
            if (token.startsWith("<!--")) {
                appendIndent(sb, indent)
                sb.append(token.trim()).append('\n')
            } else if (token.startsWith("</")) {
                val tagName = token.removePrefix("</").substringBefore('>').substringBefore(' ').trim().lowercase()
                if (tagName == "pre") insidePre = false
                if (tagName in blockTags) {
                    indent = (indent - 1).coerceAtLeast(0)
                    if (!insidePre) appendIndent(sb, indent)
                    sb.append(token.trim()).append('\n')
                } else {
                    sb.append(token.trim())
                }
            } else if (token.startsWith("<")) {
                val clean = token.removePrefix("<").substringBefore('>').trim()
                val tagName = clean.substringBefore(' ').removeSuffix("/").lowercase()
                val selfClosing = token.trimEnd().endsWith("/>") || tagName in voidTags
                if (tagName in blockTags && !insidePre) {
                    appendIndent(sb, indent)
                    sb.append(token.trim()).append('\n')
                    if (!selfClosing) indent++
                    if (tagName == "pre") insidePre = true
                } else if (tagName == "br" && !insidePre) {
                    sb.append(token.trim()).append('\n')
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
                        sb.append(trimmed).append('\n')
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
