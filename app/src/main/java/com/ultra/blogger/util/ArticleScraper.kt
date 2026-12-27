package com.ultra.blogger.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class ScrapedArticle(
    val url: String,
    val title: String,
    val content: String
)

object ArticleScraper {
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    private const val MAX_HTML_BYTES = 2 * 1024 * 1024 // 2 MB
    private const val MIN_PARAGRAPH_CHARS = 35
    private const val MIN_ARTICLE_CHARS = 80

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val noiseBlockRegex = Regex(
        """<(script|style|noscript|svg|nav|aside|form|iframe)\b[^>]*>.*?</\1>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val headerFooterBlockRegex = Regex(
        """<(header|footer)\b[^>]*>(.*?)</\1>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val commentRegex = Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL)
    private val titleTagRegex = Regex(
        """<title\b[^>]*>(.*?)</title>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val h1TagRegex = Regex(
        """<h1\b[^>]*>(.*?)</h1>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val articleTagRegex = Regex(
        """<article\b[^>]*>(.*?)</article>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val paragraphRegex = Regex(
        """<p\b[^>]*>(.*?)</p>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val htmlTagRegex = Regex("""<[^>]+>""")
    private val whitespaceRegex = Regex("""\s+""")

    suspend fun fetchArticles(rawUrls: List<String>): Result<List<ScrapedArticle>> = withContext(Dispatchers.IO) {
        try {
            val urls = rawUrls
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(3)

            if (urls.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Masukkan minimal 1 URL artikel sumber."))
            }

            val results = mutableListOf<ScrapedArticle>()
            val errors = mutableListOf<String>()

            for (raw in urls) {
                val safeUrl = HtmlFormatter.sanitizeUrl(raw)
                if (safeUrl == null) {
                    errors.add("URL tidak valid: $raw (gunakan https:// atau http://)")
                    continue
                }
                val single = fetchSingleArticle(safeUrl)
                single.onSuccess { results.add(it) }
                    .onFailure { err -> errors.add("${safeUrl}: ${err.message ?: "gagal diambil"}") }
            }

            if (results.isEmpty()) {
                Result.failure(
                    IllegalStateException(
                        errors.joinToString("\n").ifBlank { "Gagal mengambil isi artikel dari URL sumber." }
                    )
                )
            } else {
                Result.success(results)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchSingleArticle(url: String): Result<ScrapedArticle> {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return Result.failure(
                        IllegalStateException("Situs menolak permintaan (HTTP ${response.code}).")
                    )
                }
                val bodyBytes = response.body?.byteStream()?.use { stream ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0
                    val out = java.io.ByteArrayOutputStream()
                    while (total < MAX_HTML_BYTES) {
                        val read = stream.read(buffer, 0, minOf(buffer.size, MAX_HTML_BYTES - total))
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        total += read
                    }
                    out.toByteArray()
                } ?: return Result.failure(IllegalStateException("Respons halaman kosong."))

                val charset = response.body?.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
                val html = bodyBytes.toString(charset)
                val extracted = extractFromHtml(url, html)
                if (extracted.content.length < MIN_ARTICLE_CHARS) {
                    Result.failure(
                        IllegalStateException("Isi artikel terlalu pendek atau situs membutuhkan JavaScript. Gunakan mode Tempel Teks.")
                    )
                } else {
                    Result.success(extracted)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractFromHtml(url: String, rawHtml: String): ScrapedArticle {
        val noComments = commentRegex.replace(rawHtml, " ")
        val title = h1TagRegex.find(noComments)?.groupValues?.get(1)?.let(::stripTagsClean)
            ?.takeIf { it.isNotBlank() }
            ?: titleTagRegex.find(noComments)?.groupValues?.get(1)?.let(::stripTagsClean).orEmpty()

        // Bersihkan elemen non-konten (script, nav, ads, aside, dll.)
        var cleaned = noiseBlockRegex.replace(noComments, " ")

        // Penjaga kepadatan paragraf: hanya hapus <header>/<footer> jika tidak membungkus badan artikel (>= 3 paragraf).
        cleaned = headerFooterBlockRegex.replace(cleaned) { match ->
            val inner = match.groupValues[2]
            val substantialParagraphs = paragraphRegex.findAll(inner)
                .count { stripTagsClean(it.groupValues[1]).length >= MIN_PARAGRAPH_CHARS }
            if (substantialParagraphs >= 3) inner else " "
        }

        // Prioritaskan elemen <article> jika memuat cukup paragraf substansial.
        val articleMatches = articleTagRegex.findAll(cleaned)
            .map { extractParagraphs(it.groupValues[1]) }
            .filter { it.size >= 3 }
            .maxByOrNull { list -> list.sumOf { it.length } }

        val paragraphs = articleMatches ?: extractParagraphs(cleaned)
        val content = paragraphs.joinToString("\n\n")
        return ScrapedArticle(url = url, title = title, content = content)
    }

    private fun extractParagraphs(html: String): List<String> {
        return paragraphRegex.findAll(html)
            .map { stripTagsClean(it.groupValues[1]) }
            .filter { it.length >= MIN_PARAGRAPH_CHARS }
            .distinct()
            .toList()
    }

    private fun stripTagsClean(fragment: String): String {
        val noTags = htmlTagRegex.replace(fragment, " ")
        return whitespaceRegex.replace(decodeEntities(noTags), " ").trim()
    }

    private val numericEntityRegex = Regex("""&#(x?[0-9a-fA-F]+);""")

    private fun decodeEntities(input: String): String {
        val named = input
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&rsquo;", "'")
            .replace("&lsquo;", "'")
            .replace("&rdquo;", "\"")
            .replace("&ldquo;", "\"")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
        return numericEntityRegex.replace(named) { match ->
            val raw = match.groupValues[1]
            val codePoint = if (raw.startsWith("x", ignoreCase = true)) {
                raw.substring(1).toIntOrNull(16)
            } else {
                raw.toIntOrNull(10)
            }
            if (codePoint != null && codePoint in 32..0x10FFFF && Character.isValidCodePoint(codePoint)) {
                String(Character.toChars(codePoint))
            } else {
                match.value
            }
        }
    }
}
