package com.ultra.blogger.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.net.URI
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class ScrapeOptions(
    val extractImages: Boolean = false,
    val googleTranslateEnabled: Boolean = false,
    val localCookieEnabled: Boolean = false,
    val localCookie: String = "",
    val scraperApiEnabled: Boolean = false,
    val scraperApiKey: String = "",
    val scraperApiRenderJs: Boolean = false,
    val sourceQsEnabled: Boolean = false,
    val sourceQs: String = "",
    val sourceQsExclude: String = "",
    val sourceQsLocalEnabled: Boolean = false,
    val sourceQsLocalRules: String = ""
)

data class ScrapeAttemptLog(
    val method: String,
    val downloadOk: Boolean,
    val downloadMessage: String = "",
    val parseOk: Boolean? = null,
    val parseMessage: String = "",
    val rawHtml: String? = null
)

data class ScrapedArticle(
    val url: String,
    val title: String,
    val content: String,
    val via: String = "local",
    val mainImageUrl: String = "",
    val mainImageCredit: String = "",
    val contentImages: List<ScrapedImageRef> = emptyList(),
    val attemptLog: List<ScrapeAttemptLog> = emptyList()
)

data class SourceScrapeLog(
    val sourceNumber: Int,
    val url: String,
    val success: Boolean,
    val via: String = "",
    val attemptLog: List<ScrapeAttemptLog> = emptyList()
)

data class ScrapeBatchResult(
    val articles: List<ScrapedArticle>,
    val warnings: List<String> = emptyList(),
    val sourceLogs: List<SourceScrapeLog> = emptyList()
)

object ArticleScraper {
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private const val MAX_HTML_BYTES = 3 * 1024 * 1024 // 3 MB
    private const val MIN_PARAGRAPH_CHARS = 35
    private const val MIN_ARTICLE_CHARS = 80
    private const val MAX_CONTENT_IMAGES = 8

    private val normalClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val scraperApiClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val noiseBlockRegex = Regex(
        """<(script|style|noscript|svg|nav|aside|form|iframe|select|option|button)\b[^>]*>.*?</\1>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val headerFooterBlockRegex = Regex(
        """<(header|footer)\b[^>]*>(.*?)</\1>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val commentRegex = Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL)
    private val titleTagRegex = Regex("""<title\b[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val h1TagRegex = Regex("""<h1\b[^>]*>(.*?)</h1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val articleTagRegex = Regex("""<article\b[^>]*>(.*?)</article>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val paragraphRegex = Regex("""<p\b[^>]*>(.*?)</p>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val metaTagRegex = Regex("""<meta\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val linkTagRegex = Regex("""<link\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val imgTagRegex = Regex("""<img\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val figureBlockRegex = Regex("""<figure\b[^>]*>(.*?)</figure>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val jsonLdScriptRegex = Regex(
        """<script\b[^>]*type\s*=\s*["']application/ld\+json["'][^>]*>(.*?)</script>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val figcaptionRegex = Regex("""<figcaption\b[^>]*>(.*?)</figcaption>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val attrRegex = Regex("""([a-zA-Z_:][a-zA-Z0-9_.:-]*)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'=<>`]+))""")
    private val htmlTagRegex = Regex("""<[^>]+>""")
    private val whitespaceRegex = Regex("""\s+""")
    private val numericEntityRegex = Regex("""&#(x?[0-9a-fA-F]+);""")
    private val agencyRegex = Regex(
        """(?:reuters|antara|afp|ap photo|associated press|getty|epa|pool|bloomberg|wireimage|istock|shutterstock|dok\.?\s|foto\s|photo\s|courtesy|via\s|handout|press|agency|media|document|arsip|istana|kementerian|instagram|facebook|x\.com|twitter)""",
        RegexOption.IGNORE_CASE
    )
    private val parenRegex = Regex("""\(([^()]{2,180})\)""")
    private val ignoredBodyBlocksRegex = Regex(
        """<(figure|figcaption|picture|advertisement)\b[^>]*>.*?</\1>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val buttonGiftParagraphRegex = Regex(
        """<p\b[^>]*>(?:(?!</p>).)*(?:class|id)\s*=\s*["'][^"']*buttongift[^"']*["'](?:(?!</p>).)*</p>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val boilerplatePhrases = setOf("scroll to continue with content")

    suspend fun fetchArticles(
        rawUrls: List<String>,
        options: ScrapeOptions = ScrapeOptions()
    ): Result<ScrapeBatchResult> = withContext(Dispatchers.IO) {
        try {
            val urls = rawUrls
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(3)

            if (urls.size < 2) {
                return@withContext Result.failure(
                    IllegalArgumentException("Minimal 2 URL sumber diperlukan (Sumber 1 & Sumber 2 wajib).")
                )
            }

            val results = mutableListOf<ScrapedArticle>()
            val warnings = mutableListOf<String>()
            val sourceLogs = mutableListOf<SourceScrapeLog>()

            for ((idx, raw) in urls.withIndex()) {
                val sourceNum = idx + 1
                val safeBaseUrl = HtmlFormatter.sanitizeUrl(raw)
                if (safeBaseUrl == null || !(safeBaseUrl.startsWith("http://", true) || safeBaseUrl.startsWith("https://", true))) {
                    warnings.add("Sumber $sourceNum: URL tidak valid ($raw).")
                    sourceLogs.add(SourceScrapeLog(sourceNum, raw, success = false))
                    continue
                }
                val targetUrl = applyQueryStringRules(safeBaseUrl, options)
                val (article, attempts, err) = extractArticleWithFallback(targetUrl, safeBaseUrl, options)
                if (article != null) {
                    results.add(article)
                    sourceLogs.add(
                        SourceScrapeLog(
                            sourceNumber = sourceNum,
                            url = safeBaseUrl,
                            success = true,
                            via = article.via,
                            attemptLog = attempts
                        )
                    )
                } else {
                    warnings.add("Sumber $sourceNum (${domainOf(safeBaseUrl)}): ${err?.message ?: "gagal diambil"}")
                    sourceLogs.add(
                        SourceScrapeLog(
                            sourceNumber = sourceNum,
                            url = safeBaseUrl,
                            success = false,
                            attemptLog = attempts
                        )
                    )
                }
            }

            Result.success(ScrapeBatchResult(articles = results, warnings = warnings, sourceLogs = sourceLogs))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractArticleWithFallback(
        fetchUrl: String,
        originalUrl: String,
        options: ScrapeOptions
    ): Triple<ScrapedArticle?, List<ScrapeAttemptLog>, Throwable?> {
        val attempts = mutableListOf<ScrapeAttemptLog>()
        var lastError: Throwable? = null

        val methods = mutableListOf<Pair<String, () -> Result<String>>>()
        methods.add("local" to { fetchLocal(fetchUrl, options) })
        if (options.googleTranslateEnabled) {
            methods.add("google_translate" to { fetchViaGoogleTranslate(fetchUrl) })
        }
        if (options.scraperApiEnabled && options.scraperApiKey.isNotBlank()) {
            val viaLabel = if (options.scraperApiRenderJs) "scraperapi_render" else "scraperapi"
            methods.add(viaLabel to { fetchViaScraperApi(fetchUrl, options.scraperApiKey.trim(), options.scraperApiRenderJs) })
        }

        for ((methodName, fetcher) in methods) {
            val htmlResult = fetcher()
            if (htmlResult.isFailure) {
                val msg = htmlResult.exceptionOrNull()?.message ?: "Download gagal"
                attempts.add(ScrapeAttemptLog(method = methodName, downloadOk = false, downloadMessage = msg))
                lastError = htmlResult.exceptionOrNull()
                continue
            }

            val html = htmlResult.getOrNull().orEmpty()
            if (html.isBlank()) {
                val msg = "Respons HTML kosong."
                attempts.add(ScrapeAttemptLog(method = methodName, downloadOk = false, downloadMessage = msg))
                lastError = IllegalStateException(msg)
                continue
            }

            val extracted = extractFromHtml(originalUrl, html, options.extractImages)
            if (extracted.content.length < MIN_ARTICLE_CHARS) {
                val msg = "Isi terlalu pendek (${extracted.content.length} kar) atau halaman membutuhkan JavaScript."
                attempts.add(
                    ScrapeAttemptLog(
                        method = methodName,
                        downloadOk = true,
                        parseOk = false,
                        parseMessage = msg,
                        rawHtml = html
                    )
                )
                lastError = IllegalStateException(msg)
                continue
            }

            attempts.add(ScrapeAttemptLog(method = methodName, downloadOk = true, parseOk = true, rawHtml = html))
            return Triple(extracted.copy(via = methodName, attemptLog = attempts), attempts, null)
        }

        return Triple(null, attempts, lastError ?: IllegalStateException("Semua metode scraping gagal."))
    }

    private fun fetchLocal(url: String, options: ScrapeOptions): Result<String> {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")
        if (options.localCookieEnabled && options.localCookie.isNotBlank()) {
            val normalizedCookie = normalizeCookieString(options.localCookie)
            if (normalizedCookie.isNotEmpty()) {
                builder.header("Cookie", normalizedCookie)
            }
        }
        return executeHtmlRequest(normalClient, builder.get().build(), "Lokal")
    }

    private fun fetchViaGoogleTranslate(url: String): Result<String> {
        val encoded = URLEncoder.encode(url, "UTF-8")
        val proxyUrl = "https://translate.google.com/translate?sl=auto&tl=en&u=$encoded"
        val request = Request.Builder()
            .url(proxyUrl)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8")
            .get()
            .build()
        return executeHtmlRequest(normalClient, request, "Google Translate Proxy")
    }

    private fun fetchViaScraperApi(url: String, apiKey: String, renderJs: Boolean): Result<String> {
        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val encodedUrl = URLEncoder.encode(url, "UTF-8")
        val renderPart = if (renderJs) "&render=true" else ""
        val endpoint = "https://api.scraperapi.com/?api_key=$encodedKey&url=$encodedUrl$renderPart"
        val request = Request.Builder()
            .url(endpoint)
            .header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8")
            .get()
            .build()
        return executeHtmlRequest(scraperApiClient, request, "ScraperAPI")
    }

    private fun executeHtmlRequest(client: OkHttpClient, request: Request, label: String): Result<String> {
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val snippet = if (label == "ScraperAPI") {
                        response.body?.string()?.take(180)?.replace(htmlTagRegex, " ")?.trim().orEmpty()
                    } else ""
                    val detail = if (snippet.isNotBlank()) " ($snippet)" else ""
                    return Result.failure(IllegalStateException("$label HTTP ${response.code}$detail."))
                }
                val body = response.body ?: return Result.failure(IllegalStateException("Respons $label kosong."))
                val charset = body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
                val bytes = body.byteStream().use { stream ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0
                    val out = ByteArrayOutputStream()
                    while (total < MAX_HTML_BYTES) {
                        val read = stream.read(buffer, 0, minOf(buffer.size, MAX_HTML_BYTES - total))
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        total += read
                    }
                    out.toByteArray()
                }
                Result.success(bytes.toString(charset))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun normalizeCookieString(rawCookie: String): String {
        val cleaned = rawCookie.trim()
            .replace(Regex("""\s*[\r\n]+\s*"""), "; ")
            .replace(Regex(""";\s*;"""), ";")
            .trim(';', ' ', '\t', '\r', '\n')
        return cleaned
    }

    internal fun applyQueryStringRules(url: String, options: ScrapeOptions): String {
        val host = domainOf(url).lowercase()
        if (host.isBlank()) return url

        // 1. Aturan lokal per-domain (prioritas utama)
        if (options.sourceQsLocalEnabled && options.sourceQsLocalRules.isNotBlank()) {
            val localQs = activeRuleLines(options.sourceQsLocalRules).firstNotNullOfOrNull { line ->
                val parts = line.split(whitespaceRegex, limit = 2)
                if (parts.size != 2) return@firstNotNullOfOrNull null
                val ruleDomain = normalizeDomain(parts[0])
                val ruleQs = cleanQueryString(parts[1])
                if (ruleDomain.isNotEmpty() && ruleQs.isNotEmpty() && matchesDomain(host, ruleDomain)) ruleQs else null
            }
            if (localQs != null) return appendQueryString(url, localQs)
        }

        // 2. Global query string (kecuali domain dikecualikan)
        if (options.sourceQsEnabled && options.sourceQs.isNotBlank()) {
            val globalQs = cleanQueryString(options.sourceQs)
            val isExcluded = activeRuleLines(options.sourceQsExclude).any { matchesDomain(host, normalizeDomain(it)) }
            if (globalQs.isNotEmpty() && !isExcluded) {
                return appendQueryString(url, globalQs)
            }
        }
        return url
    }

    private fun activeRuleLines(raw: String): Sequence<String> =
        raw.lineSequence().map(String::trim).filter { it.isNotEmpty() && !it.startsWith("#") }

    private fun normalizeDomain(domain: String): String =
        domain.trim().lowercase().removePrefix("www.")

    private fun cleanQueryString(raw: String): String =
        raw.trim().removePrefix("?").removePrefix("&")

    private fun appendQueryString(url: String, qs: String): String {
        val base = url.substringBefore('#')
        val fragment = url.substringAfter('#', missingDelimiterValue = "")
        val sep = if ('?' in base) "&" else "?"
        return if (fragment.isEmpty() && '#' !in url) "$base$sep$qs" else "$base$sep$qs#$fragment"
    }

    private fun matchesDomain(host: String, ruleDomain: String): Boolean =
        host == ruleDomain || host.endsWith(".$ruleDomain")

    fun domainOf(url: String): String {
        return try {
            URI(url).host.orEmpty().removePrefix("www.")
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractBalancedArticleBlocks(html: String): List<String> {
        val tagRegex = Regex("""<(/?)article\b[^>]*>""", RegexOption.IGNORE_CASE)
        val blocks = mutableListOf<String>()
        var depth = 0
        var contentStart = -1
        for (match in tagRegex.findAll(html)) {
            val isClosing = match.groupValues[1] == "/"
            if (!isClosing) {
                if (depth == 0) contentStart = match.range.last + 1
                depth++
            } else if (depth > 0) {
                depth--
                if (depth == 0 && contentStart in 0..match.range.first) {
                    blocks.add(html.substring(contentStart, match.range.first))
                    contentStart = -1
                }
            }
        }
        return blocks
    }

    private fun extractFromHtml(url: String, rawHtml: String, extractImages: Boolean): ScrapedArticle {
        val noComments = commentRegex.replace(rawHtml, " ")
        val title = h1TagRegex.find(noComments)?.groupValues?.get(1)?.let(::stripTagsClean)
            ?.takeIf { it.isNotBlank() }
            ?: titleTagRegex.find(noComments)?.groupValues?.get(1)?.let(::stripTagsClean).orEmpty()

        // Ekstrak gambar SEBELUM elemen non-konten (figure/header) dihapus.
        val rawMainImg = if (extractImages) extractMainImage(noComments, url) else ""
        val rawMainCredit = if (extractImages && rawMainImg.isNotBlank()) {
            extractCreditForImage(noComments, rawMainImg, url)
        } else ""

        var cleaned = noiseBlockRegex.replace(noComments, " ")
        cleaned = headerFooterBlockRegex.replace(cleaned) { match ->
            val inner = match.groupValues[2]
            val substantialParagraphs = paragraphRegex.findAll(inner)
                .count { stripTagsClean(it.groupValues[1]).length >= MIN_PARAGRAPH_CHARS }
            if (substantialParagraphs >= 3) inner else " "
        }

        val bestArticleHtml = extractBalancedArticleBlocks(cleaned)
            .maxByOrNull { extractParagraphs(it).sumOf { p -> p.length } }
        val articleBodyHtml = if (bestArticleHtml != null && extractParagraphs(bestArticleHtml).size >= 3) {
            bestArticleHtml
        } else {
            cleaned
        }

        val contentImages = if (extractImages) {
            extractContentImages(articleBodyHtml, url, rawMainImg)
        } else {
            emptyList()
        }

        val bodyWithoutMediaAndPromo = buttonGiftParagraphRegex.replace(
            ignoredBodyBlocksRegex.replace(articleBodyHtml, " "),
            " "
        )
        val paragraphs = extractParagraphs(bodyWithoutMediaAndPromo)
        val content = paragraphs.joinToString("\n\n")
        return ScrapedArticle(
            url = url,
            title = title,
            content = content,
            mainImageUrl = rawMainImg,
            mainImageCredit = rawMainCredit,
            contentImages = contentImages
        )
    }

    private fun extractMainImage(html: String, baseUrl: String): String {
        // 1. og:image
        metaTagRegex.findAll(html).forEach { match ->
            val attrs = parseAttributes(match.value)
            val prop = attrs["property"]?.lowercase().orEmpty()
            if (prop == "og:image" || prop == "og:image:secure_url") {
                val resolved = resolveUrl(attrs["content"].orEmpty(), baseUrl)
                if (resolved.isNotBlank()) return resolved
            }
        }
        // 2. twitter:image
        metaTagRegex.findAll(html).forEach { match ->
            val attrs = parseAttributes(match.value)
            val name = attrs["name"]?.lowercase().orEmpty()
            if (name == "twitter:image" || name == "twitter:image:src") {
                val resolved = resolveUrl(attrs["content"].orEmpty(), baseUrl)
                if (resolved.isNotBlank()) return resolved
            }
        }
        // 3. <link rel="image_src">
        linkTagRegex.findAll(html).forEach { match ->
            val attrs = parseAttributes(match.value)
            val rel = attrs["rel"]?.lowercase().orEmpty()
            if (rel.split(whitespaceRegex).contains("image_src")) {
                val resolved = resolveUrl(attrs["href"].orEmpty(), baseUrl)
                if (resolved.isNotBlank()) return resolved
            }
        }
        // 4. First substantial <img>
        imgTagRegex.findAll(html).forEach { match ->
            val attrs = parseAttributes(match.value)
            val w = attrs["width"]?.toIntOrNull() ?: 0
            val h = attrs["height"]?.toIntOrNull() ?: 0
            if ((w in 1..149) || (h in 1..149)) return@forEach
            val src = bestImageSrc(attrs)
            val resolved = resolveUrl(src, baseUrl)
            if (resolved.isNotBlank()) return resolved
        }
        return ""
    }

    private fun extractContentImages(contentHtml: String, baseUrl: String, excludeMainUrl: String): List<ScrapedImageRef> {
        val seen = mutableSetOf<String>()
        if (excludeMainUrl.isNotBlank()) {
            seen.add(normalizeImageDedupKey(excludeMainUrl))
        }
        val results = mutableListOf<ScrapedImageRef>()

        // Kumpulkan map caption dari <figure> jika ada
        val figureCaptions = mutableListOf<Pair<String, String>>()
        figureBlockRegex.findAll(contentHtml).forEach { fMatch ->
            val figInner = fMatch.groupValues[1]
            val cap = figcaptionRegex.find(figInner)?.groupValues?.get(1)?.let(::stripTagsClean).orEmpty()
            if (cap.isNotBlank()) {
                imgTagRegex.findAll(figInner).forEach { im ->
                    val resolved = resolveUrl(bestImageSrc(parseAttributes(im.value)), baseUrl)
                    if (resolved.isNotBlank()) {
                        figureCaptions.add(normalizeImageDedupKey(resolved) to cleanCreditText(cap))
                    }
                }
            }
        }
        val captionMap = figureCaptions.toMap()

        for (match in imgTagRegex.findAll(contentHtml)) {
            if (results.size >= MAX_CONTENT_IMAGES) break
            val attrs = parseAttributes(match.value)
            val w = attrs["width"]?.toIntOrNull() ?: 0
            val h = attrs["height"]?.toIntOrNull() ?: 0
            if ((w in 1..149) || (h in 1..149)) continue

            val resolved = resolveUrl(bestImageSrc(attrs), baseUrl)
            if (resolved.isBlank()) continue
            val dedupKey = normalizeImageDedupKey(resolved)
            if (dedupKey.isBlank() || !seen.add(dedupKey)) continue

            val alt = stripTagsClean(attrs["alt"].orEmpty())
            val attrCredit = listOf("data-credit", "data-photo-credit", "data-photographer", "data-attribution", "data-copyright")
                .firstNotNullOfOrNull { key -> attrs[key]?.let(::stripTagsClean)?.takeIf { it.length in 2..180 } }
            val credit = attrCredit ?: captionMap[dedupKey].orEmpty()

            results.add(
                ScrapedImageRef(
                    src = resolved,
                    alt = alt,
                    credit = credit,
                    sourceUrl = baseUrl
                )
            )
        }
        return results
    }

    private fun extractJsonLdImageCredit(html: String, imageUrl: String): String {
        val targetKey = normalizeImageDedupKey(imageUrl)
        jsonLdScriptRegex.findAll(html).forEach { match ->
            val raw = match.groupValues[1].trim()
            if (raw.isEmpty()) return@forEach
            val parsed = try {
                if (raw.startsWith("[")) JSONArray(raw) else JSONObject(raw)
            } catch (_: Exception) {
                return@forEach
            }
            val objects = mutableListOf<JSONObject>()
            when (parsed) {
                is JSONArray -> for (i in 0 until parsed.length()) parsed.optJSONObject(i)?.let(objects::add)
                is JSONObject -> {
                    val graph = parsed.optJSONArray("@graph")
                    if (graph != null) {
                        for (i in 0 until graph.length()) graph.optJSONObject(i)?.let(objects::add)
                    } else {
                        objects.add(parsed)
                    }
                }
            }
            for (obj in objects) {
                val imgField = obj.opt("image") ?: continue
                val candidates = mutableListOf<JSONObject>()
                when (imgField) {
                    is JSONObject -> candidates.add(imgField)
                    is JSONArray -> for (i in 0 until imgField.length()) {
                        imgField.optJSONObject(i)?.let(candidates::add)
                    }
                }
                for (imgObj in candidates) {
                    val candUrl = imgObj.optString("url").ifBlank { imgObj.optString("contentUrl") }
                    if (candUrl.isNotBlank() && targetKey.isNotBlank() &&
                        normalizeImageDedupKey(candUrl) != targetKey
                    ) continue
                    for (key in listOf("creditText", "copyrightNotice", "attribution")) {
                        val value = imgObj.optString(key).trim()
                        if (value.isNotEmpty()) {
                            val cleaned = cleanCreditText(stripTagsClean(value))
                            if (cleaned.length in 2..180) return cleaned
                        }
                    }
                }
            }
        }
        return ""
    }

    private fun extractCreditForImage(html: String, imageUrl: String, baseUrl: String): String {
        val jsonLdCredit = extractJsonLdImageCredit(html, imageUrl)
        if (jsonLdCredit.isNotBlank()) return jsonLdCredit
        val targetKey = normalizeImageDedupKey(imageUrl)
        figureBlockRegex.findAll(html).forEach { fMatch ->
            val inner = fMatch.groupValues[1]
            val cap = figcaptionRegex.find(inner)?.groupValues?.get(1)?.let(::stripTagsClean).orEmpty()
            if (cap.isBlank()) return@forEach
            val matchesImg = imgTagRegex.findAll(inner).any { im ->
                val resolved = resolveUrl(bestImageSrc(parseAttributes(im.value)), baseUrl)
                normalizeImageDedupKey(resolved) == targetKey
            }
            if (matchesImg) {
                val cleaned = cleanCreditText(cap)
                if (cleaned.length in 2..180) return cleaned
            }
        }
        return ""
    }

    private fun cleanCreditText(raw: String): String {
        val text = whitespaceRegex.replace(raw.trim(), " ")
            .replace(Regex("""^(?:photo|foto)\s*(?:credit|kredit)?\s*[:\-]\s*""", RegexOption.IGNORE_CASE), "")
        val parenMatches = parenRegex.findAll(text).map { it.groupValues[1].trim() }.toList().asReversed()
        for (candidate in parenMatches) {
            if (agencyRegex.containsMatchIn(candidate)) return candidate
            if (candidate.matches(Regex("""^[A-Z0-9][A-Z0-9 .&/_\-]{2,179}$""")) &&
                (candidate.contains('/') || candidate.contains(" - "))
            ) {
                return candidate
            }
        }
        return text
    }

    private fun bestImageSrc(attrs: Map<String, String>): String {
        for (key in listOf("src", "data-src", "data-lazy-src", "data-original")) {
            val v = attrs[key]?.trim().orEmpty()
            if (v.isNotEmpty() && !v.startsWith("data:", ignoreCase = true)) return v
        }
        for (key in listOf("srcset", "data-srcset")) {
            val srcset = attrs[key]?.trim().orEmpty()
            if (srcset.isNotEmpty()) {
                val first = srcset.split(',').firstOrNull()?.trim()?.split(whitespaceRegex)?.firstOrNull().orEmpty()
                if (first.isNotEmpty() && !first.startsWith("data:", ignoreCase = true)) return first
            }
        }
        return ""
    }

    private fun resolveUrl(rawSrc: String, baseUrl: String): String {
        val src = decodeEntities(rawSrc.trim())
        if (src.isEmpty() || src.startsWith("data:", ignoreCase = true)) return ""
        return try {
            val resolved = when {
                src.startsWith("http://", true) || src.startsWith("https://", true) -> src
                src.startsWith("//") -> {
                    val scheme = URI(baseUrl).scheme ?: "https"
                    "$scheme:$src"
                }
                else -> URI(baseUrl).resolve(src).toString()
            }
            HtmlFormatter.sanitizeUrl(resolved)?.takeIf {
                it.startsWith("http://", true) || it.startsWith("https://", true)
            }.orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    fun normalizeImageDedupKey(url: String): String {
        return try {
            val uri = URI(url.trim())
            val host = uri.host?.lowercase().orEmpty()
            val rawPath = uri.path.orEmpty().trimEnd('/').lowercase()
            if (host.isBlank()) return url.trim().lowercase()
            val normalizedPath = if (rawPath.contains('.')) {
                val lastSlash = rawPath.lastIndexOf('/')
                val lastDot = rawPath.lastIndexOf('.')
                if (lastDot > lastSlash) rawPath.substring(0, lastDot) else rawPath
            } else {
                rawPath
            }
            if (normalizedPath.isBlank()) "$host|$rawPath" else "$host|$normalizedPath"
        } catch (_: Exception) {
            url.trim().lowercase()
        }
    }

    private fun parseAttributes(tagHtml: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        attrRegex.findAll(tagHtml).forEach { m ->
            val key = m.groupValues[1].lowercase()
            val value = m.groupValues[2].ifEmpty { m.groupValues[3].ifEmpty { m.groupValues[4] } }
            map[key] = value
        }
        return map
    }

    private fun extractParagraphs(html: String): List<String> {
        return paragraphRegex.findAll(html)
            .map { stripTagsClean(it.groupValues[1]) }
            .filter { it.length >= MIN_PARAGRAPH_CHARS && !boilerplatePhrases.contains(it.lowercase()) }
            .distinct()
            .toList()
    }

    private fun stripTagsClean(fragment: String): String {
        val noTags = htmlTagRegex.replace(fragment, " ")
        return whitespaceRegex.replace(decodeEntities(noTags), " ").trim()
    }

    private fun decodeEntities(input: String): String {
        val named = input
            .replace("&nbsp;", " ")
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
        val numericDecoded = numericEntityRegex.replace(named) { match ->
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
        return numericDecoded.replace("&amp;", "&")
    }
}
