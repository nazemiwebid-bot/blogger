package com.ultra.blogger.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil

data class ContentStats(
    val wordCount: Int,
    val charCount: Int,
    val lineCount: Int,
    val imageCount: Int,
    val linkCount: Int,
    val readingTimeMinutes: Int
)

object PostStatsHelper {
    private val imgRegex = Regex("<img\\b", RegexOption.IGNORE_CASE)
    private val linkRegex = Regex("<a\\b", RegexOption.IGNORE_CASE)
    private val whitespaceRegex = Regex("\\s+")
    private val idLocale: Locale = Locale.forLanguageTag("id-ID")
    private val isoPatterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ss'Z'"
    )

    fun calculate(htmlContent: String): ContentStats {
        if (htmlContent.isBlank()) {
            return ContentStats(0, 0, 1, 0, 0, 0)
        }
        val plainText = HtmlFormatter.toPlainText(htmlContent)
        val words = if (plainText.isBlank()) {
            0
        } else {
            plainText.split(whitespaceRegex).count { it.isNotBlank() }
        }
        val chars = plainText.length
        val lines = htmlContent.lines().size.coerceAtLeast(1)
        val images = imgRegex.findAll(htmlContent).count()
        val links = linkRegex.findAll(htmlContent).count()
        val readingTime = if (words == 0) 0 else ceil(words / 200.0).toInt().coerceAtLeast(1)

        return ContentStats(
            wordCount = words,
            charCount = chars,
            lineCount = lines,
            imageCount = images,
            linkCount = links,
            readingTimeMinutes = readingTime
        )
    }

    fun formatNumber(value: Long): String {
        return NumberFormat.getIntegerInstance(idLocale).format(value)
    }

    fun formatNumber(value: Int): String = formatNumber(value.toLong())

    fun formatIsoDate(isoString: String?): String {
        if (isoString.isNullOrBlank()) return "-"
        for (pattern in isoPatterns) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US)
                if (pattern.endsWith("'Z'")) {
                    parser.timeZone = TimeZone.getTimeZone("UTC")
                }
                val date = parser.parse(isoString) ?: continue
                val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", idLocale)
                return formatter.format(date)
            } catch (_: Exception) {
                // Coba pola berikutnya
            }
        }
        return isoString.take(10)
    }
}
