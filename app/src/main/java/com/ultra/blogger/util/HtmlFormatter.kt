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
        "blockquote", "pre", "figure", "figcaption", "form", "script", "style"
    )
    private val rawWhitespaceTags = setOf("pre", "script", "style")

    private val knownHtmlTagPattern =
        "a|abbr|address|article|aside|b|blockquote|body|br|button|caption|cite|code|col|colgroup|" +
            "dd|del|details|div|dl|dt|em|figcaption|figure|footer|form|h[1-6]|head|header|hr|html|" +
            "i|iframe|img|input|ins|kbd|label|li|link|main|mark|meta|nav|ol|p|picture|pre|q|s|" +
            "script|section|select|small|source|span|strong|style|sub|summary|sup|table|tbody|td|" +
            "textarea|tfoot|th|thead|time|title|tr|u|ul|var|video|wbr"
    private val htmlTagDetectRegex = Regex(
        "(<!--.*?-->|</?(?:$knownHtmlTagPattern)(?:\\s[^>]*)?/?>)",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val paragraphSplitRegex = Regex("\\r?\\n\\s*\\r?\\n")
    private val mdImageRegex = Regex("!\\[([^\\]]*)]\\(([^)\\s]+)\\)")
    private val mdLinkRegex = Regex("\\[([^\\]]+)]\\(([^)\\s]+)\\)")
    private val mdBoldRegex = Regex("\\*\\*(.+?)\\*\\*")
    private val mdItalicRegex = Regex("(?<!\\*)\\*(?!\\*)(.+?)(?<!\\*)\\*(?!\\*)")

    fun containsHtmlTags(text: String): Boolean {
        return htmlTagDetectRegex.containsMatchIn(text)
    }

    fun escapeHtml(text: String): String {
        val sb = StringBuilder(text.length + 16)
        for (ch in text) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun escapeAttribute(value: String): String {
        val sb = StringBuilder(value.length + 16)
        for (ch in value) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&#39;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun sanitizeUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase()
        val isSafe = lower.startsWith("https://") ||
            lower.startsWith("http://") ||
            lower.startsWith("mailto:") ||
            lower.startsWith("/") ||
            lower.startsWith("#")
        return if (isSafe) trimmed else null
    }

    /**
     * Mengubah teks dari Mode Penulis (teks biasa / Markdown ringan) menjadi HTML aman & rapi.
     * Jika teks sudah terdeteksi sebagai HTML lengkap, hanya di-pretty-print.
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
        val placeholders = mutableListOf<String>()
        fun stash(htmlFragment: String): String {
            val idx = placeholders.size
            placeholders.add(htmlFragment)
            return "\u0000UB_TOKEN_${idx}\u0000"
        }

        // Ganti gambar & tautan terlebih dulu lalu escape sisa teks biasa.
        var result = mdImageRegex.replace(line) { match ->
            val alt = escapeAttribute(match.groupValues[1])
            val safeUrl = sanitizeUrl(match.groupValues[2])
            if (safeUrl != null) {
                stash("<img src=\"${escapeAttribute(safeUrl)}\" alt=\"$alt\" style=\"max-width:100%;\" />")
            } else {
                match.value
            }
        }
        result = mdLinkRegex.replace(result) { match ->
            val label = escapeHtml(match.groupValues[1])
            val safeUrl = sanitizeUrl(match.groupValues[2])
            if (safeUrl != null) {
                stash("<a href=\"${escapeAttribute(safeUrl)}\" target=\"_blank\" rel=\"noopener noreferrer\">$label</a>")
            } else {
                match.value
            }
        }

        result = escapeHtml(result)
        result = mdBoldRegex.replace(result) { match -> "<b>${match.groupValues[1]}</b>" }
        result = mdItalicRegex.replace(result) { match -> "<i>${match.groupValues[1]}</i>" }

        for (i in placeholders.indices) {
            result = result.replace("\u0000UB_TOKEN_${i}\u0000", placeholders[i])
        }
        return result
    }

    /**
     * Mengubah HTML menjadi teks biasa yang aman untuk snippet daftar dan statistik.
     */
    fun toPlainText(html: String): String {
        if (html.isBlank()) return ""
        return Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT)
            .toString()
            .replace('\u00A0', ' ')
            .trim()
    }

    fun htmlToReadableText(html: String): String = toPlainText(html)

    /**
     * Tokenizer HTML sederhana yang menghormati tanda kutip pada atribut (misal '>' di dalam "...").
     */
    private fun tokenizeHtml(rawHtml: String): List<String> {
        val tokens = mutableListOf<String>()
        var i = 0
        val len = rawHtml.length
        while (i < len) {
            if (rawHtml[i] == '<') {
                if (rawHtml.startsWith("<!--", i)) {
                    val end = rawHtml.indexOf("-->", i + 4)
                    if (end == -1) {
                        tokens.add(rawHtml.substring(i))
                        break
                    } else {
                        tokens.add(rawHtml.substring(i, end + 3))
                        i = end + 3
                    }
                } else {
                    var j = i + 1
                    var quote: Char? = null
                    while (j < len) {
                        val c = rawHtml[j]
                        if (quote != null) {
                            if (c == quote) quote = null
                        } else if (c == '"' || c == '\'') {
                            quote = c
                        } else if (c == '>') {
                            j++
                            break
                        }
                        j++
                    }
                    tokens.add(rawHtml.substring(i, j))
                    i = j
                }
            } else {
                val nextTag = rawHtml.indexOf('<', i)
                if (nextTag == -1) {
                    tokens.add(rawHtml.substring(i))
                    break
                } else {
                    tokens.add(rawHtml.substring(i, nextTag))
                    i = nextTag
                }
            }
        }
        return tokens
    }

    fun prettyPrint(rawHtml: String): String {
        if (rawHtml.isBlank()) return ""
        val sb = StringBuilder()
        var indent = 0
        var activeRawTag: String? = null

        tokenizeHtml(rawHtml).forEach { token ->
            if (token.startsWith("<!--")) {
                if (activeRawTag != null) {
                    sb.append(token)
                } else {
                    appendIndent(sb, indent)
                    sb.append(token.trim()).append('\n')
                }
            } else if (token.startsWith("</")) {
                val tagName = token.removePrefix("</").substringBefore('>').trim().substringBefore(' ').lowercase()
                if (activeRawTag != null && tagName != activeRawTag) {
                    sb.append(token)
                } else {
                    if (tagName == activeRawTag) activeRawTag = null
                    if (tagName in blockTags) {
                        indent = (indent - 1).coerceAtLeast(0)
                        appendIndent(sb, indent)
                        sb.append(token.trim()).append('\n')
                    } else {
                        sb.append(token.trim())
                    }
                }
            } else if (token.startsWith("<")) {
                if (activeRawTag != null) {
                    sb.append(token)
                } else {
                    val clean = token.removePrefix("<").removeSuffix(">").trim()
                    val tagName = clean.substringBefore(' ').substringBefore('\n').removeSuffix("/").lowercase()
                    val selfClosing = token.trimEnd().endsWith("/>") || tagName in voidTags
                    if (tagName in blockTags) {
                        appendIndent(sb, indent)
                        sb.append(token.trim()).append('\n')
                        if (!selfClosing) {
                            indent++
                            if (tagName in rawWhitespaceTags) {
                                activeRawTag = tagName
                            }
                        }
                    } else if (tagName == "br") {
                        sb.append(token.trim()).append('\n')
                    } else {
                        sb.append(token)
                    }
                }
            } else {
                if (activeRawTag != null) {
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
