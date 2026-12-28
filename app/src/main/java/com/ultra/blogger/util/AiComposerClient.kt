package com.ultra.blogger.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AiModelOption(
    val id: String,
    val name: String,
    val outputTokens: Int = 0
)

data class AiComposedArticle(
    val title: String,
    val htmlContent: String,
    val styleSlug: String,
    val usedPrompt: String,
    val sourceCopyText: String = "",
    val attemptSummary: List<String> = emptyList(),
    val warnings: List<String> = emptyList()
)

object AiComposerClient {
    const val PROVIDER_GEMINI = "gemini"
    const val DEFAULT_MODEL = "gemini-3.5-flash"

    private const val GEMINI_BASE = "https://generativelanguage.googleapis.com/v1beta/models"
    private const val MIN_BODY_CHARS = 100

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val imageMarkerRegex = Regex("""\[\[GAMBAR:(\d+)]]""", RegexOption.IGNORE_CASE)
    private val geminiVersionRegex = Regex("""gemini-(\d+)(?:\.(\d+))?""", RegexOption.IGNORE_CASE)
    private val nonTextModelRegex = Regex(
        """\b(?:tts|image|imagen|audio|video|veo|lyria|embed|embedding|live|native-audio|dialog|speech|transcribe|robotics|computer-?use|aqa|gemma|learnlm|translate|whisper|music|exp|experimental)\b""",
        RegexOption.IGNORE_CASE
    )
    private val creditPrefixRegex = Regex(
        """^(?:sumber|source|foto|photo|fotografer|photographer|credit|kredit)\s*[:\-]""",
        RegexOption.IGNORE_CASE
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val modelsClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    fun viaLabel(via: String): String = when (via) {
        "google_translate" -> "Google Translate Proxy"
        "scraperapi" -> "ScraperAPI"
        "scraperapi_render" -> "ScraperAPI (Render JS)"
        else -> "Lokal"
    }

    suspend fun rewriteArticle(
        apiKey: String,
        model: String,
        styleSlug: String,
        outputLanguage: String,
        articleText: String,
        sourceCount: Int = 1,
        reasoningEnabled: Boolean = true,
        customStylesJson: String = "[]",
        mainImageUrl: String = "",
        mainImageCredit: String = "",
        mainImageSourceUrl: String = "",
        contentImages: List<ScrapedImageRef> = emptyList(),
        sourceUrls: List<String> = emptyList(),
        showSourceLinks: Boolean = true,
        attemptSummary: List<String> = emptyList(),
        warnings: List<String> = emptyList()
    ): Result<AiComposedArticle> = withContext(Dispatchers.IO) {
        try {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("API Key Google Gemini belum diisi di Pengaturan AI.")
                )
            }
            if (articleText.trim().isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Teks artikel sumber masih kosong.")
                )
            }

            val resolvedModel = model.trim().ifBlank { DEFAULT_MODEL }
            val prompt = AiNewsStyles.buildPrompt(
                articleText = articleText,
                styleSlug = styleSlug,
                outputLanguage = outputLanguage,
                sourceCount = sourceCount,
                images = contentImages,
                customStylesJson = customStylesJson
            )

            val rawOutput = callGemini(cleanKey, resolvedModel, prompt, reasoningEnabled = reasoningEnabled)

            extractResult(
                fullText = rawOutput,
                styleSlug = styleSlug,
                usedPrompt = prompt,
                sourceCopyText = articleText.trim(),
                mainImageUrl = mainImageUrl,
                mainImageCredit = mainImageCredit,
                mainImageSourceUrl = mainImageSourceUrl,
                contentImages = contentImages,
                sourceUrls = sourceUrls,
                showSourceLinks = showSourceLinks,
                attemptSummary = attemptSummary,
                warnings = warnings
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAvailableModels(apiKey: String): Result<List<AiModelOption>> =
        withContext(Dispatchers.IO) {
            try {
                val cleanKey = apiKey.trim()
                if (cleanKey.isEmpty()) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Isi API Key Gemini terlebih dahulu untuk memuat daftar model.")
                    )
                }
                Result.success(fetchGeminiModels(cleanKey))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Hanya memuat model Gemini generasi 3 ke atas yang stabil (non-preview)
     * dan khusus pembuatan teks (tanpa TTS, audio, gambar, video, embedding, live, dll.).
     */
    private fun fetchGeminiModels(apiKey: String): List<AiModelOption> {
        val result = mutableListOf<AiModelOption>()
        val seenIds = mutableSetOf<String>()
        var pageToken: String? = null
        var pagesFetched = 0

        do {
            val url = if (pageToken.isNullOrBlank()) {
                "$GEMINI_BASE?pageSize=100"
            } else {
                "$GEMINI_BASE?pageSize=100&pageToken=${java.net.URLEncoder.encode(pageToken, "UTF-8")}"
            }
            val req = Request.Builder().url(url).header("x-goog-api-key", apiKey).get().build()
            val raw = executeGetJson(req, "Gemini Models")
            val json = JSONObject(raw)
            val arr = json.optJSONArray("models")
            if (arr == null) {
                if (pagesFetched == 0) error("Tidak ada daftar model dari Gemini.")
                break
            }
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                val methods = m.optJSONArray("supportedGenerationMethods")
                var supportsGen = false
                if (methods != null) {
                    for (j in 0 until methods.length()) {
                        if (methods.optString(j) == "generateContent") supportsGen = true
                    }
                }
                if (!supportsGen) continue

                val id = m.optString("name").removePrefix("models/")
                val displayName = m.optString("displayName").ifBlank { id }
                if (id.isBlank() || !seenIds.add(id)) continue

                // Filter 1: hanya Gemini versi mayor >= 3
                val major = parseGeminiMajorVersion(id) ?: continue
                if (major < 3) continue

                // Filter 2: sembunyikan model preview
                if (id.contains("preview", ignoreCase = true) || displayName.contains("preview", ignoreCase = true)) {
                    continue
                }

                // Filter 3: hanya pembuatan teks (abaikan TTS, audio, gambar, video, live, embedding, exp, computeruse, dll.)
                val combined = "$id $displayName"
                if (nonTextModelRegex.containsMatchIn(combined)) continue

                result.add(
                    AiModelOption(
                        id = id,
                        name = displayName,
                        outputTokens = m.optInt("outputTokenLimit", 8192)
                    )
                )
            }
            pageToken = json.optString("nextPageToken").takeIf { it.isNotBlank() }
            pagesFetched++
        } while (pageToken != null && pagesFetched < 5)

        return result.sortedWith(
            compareByDescending<AiModelOption> { modelSortScore(it.id) }.thenByDescending { it.id }
        ).ifEmpty {
            error("Tidak ada model teks Gemini 3+ stabil (non-preview) yang ditemukan.")
        }
    }

    private fun parseGeminiMajorVersion(id: String): Int? {
        val lower = id.lowercase()
        if (lower.startsWith("gemini-helium")) return 4
        return geminiVersionRegex.find(lower)?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun modelSortScore(id: String): Int {
        val lower = id.lowercase()
        val match = geminiVersionRegex.find(lower)
        val major = parseGeminiMajorVersion(lower) ?: 0
        val minor = match?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
        var score = major * 100 + minor * 10
        if (lower.contains("carbon")) score += 6
        if (lower.contains("neon")) score += 5
        if (lower.contains("helium")) score += 4
        if (lower.contains("hydrogen")) score += 3
        if (lower.contains("flash") && !lower.contains("lite")) score += 5
        if (lower.contains("pro")) score += 3
        if (lower.contains("lite")) score += 1
        return score
    }

    private fun callGemini(apiKey: String, model: String, prompt: String, reasoningEnabled: Boolean): String {
        val url = "$GEMINI_BASE/$model:generateContent"
        val major = parseGeminiMajorVersion(model) ?: 0
        val genConfig = if (major >= 3) {
            val level = if (reasoningEnabled) "high" else "medium"
            JSONObject()
                .put("thinkingConfig", JSONObject().put("thinkingLevel", level))
                .put("maxOutputTokens", 65536)
        } else {
            JSONObject()
                .put("temperature", 0.75)
                .put("topP", 0.95)
                .put("maxOutputTokens", 65536)
        }

        val body = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", prompt))
                    )
                )
            )
            .put("generationConfig", genConfig)
            .put("safetySettings", geminiSafetySettings())
            .toString()

        val raw = postJson(
            url,
            mapOf(
                "Content-Type" to "application/json",
                "x-goog-api-key" to apiKey
            ),
            body,
            "Gemini"
        )
        val json = JSONObject(raw)
        val firstCandidate = json.optJSONArray("candidates")?.optJSONObject(0)
        val finishReason = firstCandidate?.optString("finishReason").orEmpty()
        if (finishReason == "SAFETY") {
            error("Konten diblokir oleh filter keamanan Gemini.")
        }
        val parts = firstCandidate?.optJSONObject("content")?.optJSONArray("parts")
            ?: error(
                if (finishReason == "MAX_TOKENS") {
                    "Batas token habis sebelum jawaban selesai (MAX_TOKENS). Coba nonaktifkan Reasoning atau pilih model lebih ringan."
                } else {
                    "Respons Gemini tidak berisi teks (finishReason: ${finishReason.ifBlank { "unknown" }})."
                }
            )
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.optBoolean("thought", false)) continue
            sb.append(part.optString("text").orEmpty())
        }
        return sb.toString().trim().ifBlank {
            if (finishReason == "MAX_TOKENS") {
                error("Batas token habis saat proses berpikir (MAX_TOKENS). Coba nonaktifkan Reasoning atau pilih model lebih ringan.")
            } else {
                error("Respons Gemini kosong.")
            }
        }
    }

    private fun geminiSafetySettings(): JSONArray {
        val categories = listOf(
            "HARM_CATEGORY_HARASSMENT",
            "HARM_CATEGORY_HATE_SPEECH",
            "HARM_CATEGORY_SEXUALLY_EXPLICIT",
            "HARM_CATEGORY_DANGEROUS_CONTENT"
        )
        return JSONArray().apply {
            categories.forEach { cat ->
                put(JSONObject().put("category", cat).put("threshold", "BLOCK_NONE"))
            }
        }
    }

    private fun executeGetJson(request: Request, label: String): String {
        return modelsClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val apiMsg = try {
                    JSONObject(raw).optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                    null
                }
                error(apiMsg ?: "Permintaan ke $label gagal (HTTP ${response.code}).")
            }
            raw
        }
    }

    private fun postJson(url: String, headers: Map<String, String>, jsonBody: String, label: String): String {
        val builder = Request.Builder()
            .url(url)
            .post(jsonBody.toRequestBody(jsonMediaType))
        headers.forEach { (k, v) -> builder.header(k, v) }

        return client.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val apiMsg = try {
                    JSONObject(raw).optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                    null
                }
                error(apiMsg ?: "Permintaan ke $label gagal (HTTP ${response.code}).")
            }
            raw
        }
    }

    private fun extractResult(
        fullText: String,
        styleSlug: String,
        usedPrompt: String,
        sourceCopyText: String,
        mainImageUrl: String,
        mainImageCredit: String,
        mainImageSourceUrl: String,
        contentImages: List<ScrapedImageRef>,
        sourceUrls: List<String>,
        showSourceLinks: Boolean,
        attemptSummary: List<String>,
        warnings: List<String>
    ): Result<AiComposedArticle> {
        val trimmed = fullText.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalStateException("Gemini mengembalikan respons kosong."))
        }
        val newlineIdx = trimmed.indexOf('\n')
        val rawTitle = if (newlineIdx == -1) trimmed else trimmed.substring(0, newlineIdx)
        val rawBody = if (newlineIdx == -1) "" else trimmed.substring(newlineIdx + 1).trim()

        val compactBodyLen = rawBody.replace(Regex("""\s+"""), " ").trim().length
        if (compactBodyLen < MIN_BODY_CHARS) {
            return Result.failure(
                IllegalStateException(
                    "Isi artikel dari Gemini kosong atau terlalu pendek ($compactBodyLen karakter). Draf tidak dibuat — silakan coba lagi."
                )
            )
        }

        val cleanTitle = rawTitle
            .replace(Regex("""^#{1,6}\s*"""), "")
            .replace(Regex("""^(?:title|judul)\s*:\s*""", RegexOption.IGNORE_CASE), "")
            .trim(' ', '\t', '\r', '\n', '*', '_', '"')
            .ifBlank { "Artikel Tanpa Judul" }

        var html = HtmlFormatter.plainTextToHtml(rawBody)

        val usedIndices = mutableSetOf<Int>()
        html = html.replace(Regex("""<p>\s*\[\[GAMBAR:(\d+)]]\s*</p>""", RegexOption.IGNORE_CASE)) { m ->
            val idx = m.groupValues[1].toIntOrNull() ?: return@replace ""
            if (idx !in 1..contentImages.size || !usedIndices.add(idx)) return@replace ""
            buildFigureHtml(contentImages[idx - 1], cleanTitle)
        }
        html = Regex("""<p\b[^>]*>(?:(?!</p>).)*\[\[GAMBAR:\d+]](?:(?!</p>).)*</p>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .replace(html) { pMatch ->
                val block = pMatch.value
                val figures = mutableListOf<String>()
                val cleanedParagraph = imageMarkerRegex.replace(block) { m ->
                    val idx = m.groupValues[1].toIntOrNull() ?: return@replace ""
                    if (idx !in 1..contentImages.size || !usedIndices.add(idx)) return@replace ""
                    val fig = buildFigureHtml(contentImages[idx - 1], cleanTitle)
                    if (fig.isNotBlank()) figures.add(fig)
                    ""
                }.replace(Regex("""<p\b[^>]*>\s*</p>""", RegexOption.IGNORE_CASE), "").trim()
                val figBlock = figures.joinToString("\n\n")
                when {
                    cleanedParagraph.isNotBlank() && figBlock.isNotBlank() -> "$cleanedParagraph\n\n$figBlock"
                    figBlock.isNotBlank() -> figBlock
                    else -> cleanedParagraph
                }
            }
        html = imageMarkerRegex.replace(html) { m ->
            val idx = m.groupValues[1].toIntOrNull() ?: return@replace ""
            if (idx !in 1..contentImages.size || !usedIndices.add(idx)) return@replace ""
            buildFigureHtml(contentImages[idx - 1], cleanTitle)
        }

        if (mainImageUrl.isNotBlank()) {
            val hero = ScrapedImageRef(
                src = mainImageUrl,
                alt = cleanTitle,
                credit = mainImageCredit,
                sourceUrl = mainImageSourceUrl
            )
            html = buildFigureHtml(hero, cleanTitle) + "\n\n" + html
        }

        if (showSourceLinks && sourceUrls.isNotEmpty()) {
            val links = sourceUrls.mapNotNull { raw ->
                val safe = HtmlFormatter.sanitizeUrl(raw) ?: return@mapNotNull null
                val domain = ArticleScraper.domainOf(safe).ifBlank { safe }
                """<a href="${HtmlFormatter.escapeAttribute(safe)}" target="_blank" rel="noopener noreferrer">${HtmlFormatter.escapeHtml(domain)}</a>"""
            }
            if (links.isNotEmpty()) {
                html += "\n\n<p class=\"source-attribution\">Sumber: ${links.joinToString(", ")}</p>"
            }
        }

        return Result.success(
            AiComposedArticle(
                title = cleanTitle,
                htmlContent = html,
                styleSlug = styleSlug,
                usedPrompt = usedPrompt,
                sourceCopyText = sourceCopyText,
                attemptSummary = attemptSummary,
                warnings = warnings
            )
        )
    }

    private fun buildFigureHtml(img: ScrapedImageRef, articleTitle: String): String {
        val safeSrc = HtmlFormatter.sanitizeUrl(img.src) ?: return ""
        val alt = HtmlFormatter.escapeAttribute(articleTitle.ifBlank { img.alt })
        val credit = buildSourceCredit(img.credit, img.sourceUrl)
        val captionHtml = if (credit.isNotBlank()) {
            "\n  <figcaption style=\"font-size:12px;color:#666;\">${HtmlFormatter.escapeHtml(credit)}</figcaption>"
        } else ""
        return "<figure style=\"margin:16px 0;text-align:center;\">\n" +
            "  <img src=\"${HtmlFormatter.escapeAttribute(safeSrc)}\" alt=\"$alt\" loading=\"lazy\" style=\"max-width:100%;height:auto;border-radius:6px;\" />$captionHtml\n" +
            "</figure>"
    }

    private fun buildSourceCredit(rawCredit: String, sourceUrl: String): String {
        val clean = rawCredit.trim()
        if (clean.isNotEmpty()) {
            return if (creditPrefixRegex.containsMatchIn(clean)) clean else "Sumber gambar: $clean"
        }
        val domain = ArticleScraper.domainOf(sourceUrl)
        return if (domain.isNotBlank()) "Sumber gambar: $domain" else ""
    }
}
