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
    const val PROVIDER_OPENAI = "openai"
    const val PROVIDER_CLAUDE = "claude"
    const val PROVIDER_DEEPSEEK = "deepseek"

    private const val GEMINI_BASE = "https://generativelanguage.googleapis.com/v1beta/models"
    private const val OPENAI_ENDPOINT = "https://api.openai.com/v1/chat/completions"
    private const val OPENAI_MODELS_ENDPOINT = "https://api.openai.com/v1/models"
    private const val CLAUDE_ENDPOINT = "https://api.anthropic.com/v1/messages"
    private const val CLAUDE_VERSION = "2023-06-01"
    private const val DEEPSEEK_ENDPOINT = "https://api.deepseek.com/chat/completions"
    private const val DEEPSEEK_MODELS_ENDPOINT = "https://api.deepseek.com/models"
    private const val MIN_BODY_CHARS = 100

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val imageMarkerRegex = Regex("""\[\[GAMBAR:(\d+)]]""", RegexOption.IGNORE_CASE)
    private val creditPrefixRegex = Regex(
        """^(?:sumber|source|foto|photo|fotografer|photographer|credit|kredit)\s*[:\-]""",
        RegexOption.IGNORE_CASE
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    fun defaultModelFor(provider: String): String = when (provider) {
        PROVIDER_OPENAI -> "gpt-4o-mini"
        PROVIDER_CLAUDE -> "claude-haiku-4-5-20251001"
        PROVIDER_DEEPSEEK -> "deepseek-chat"
        else -> "gemini-2.5-flash"
    }

    fun providerLabel(provider: String): String = when (provider) {
        PROVIDER_OPENAI -> "OpenAI (ChatGPT)"
        PROVIDER_CLAUDE -> "Anthropic Claude"
        PROVIDER_DEEPSEEK -> "DeepSeek"
        else -> "Google Gemini"
    }

    fun viaLabel(via: String): String = when (via) {
        "google_translate" -> "Google Translate Proxy"
        "scraperapi" -> "ScraperAPI"
        "scraperapi_render" -> "ScraperAPI (Render JS)"
        else -> "Lokal"
    }

    suspend fun rewriteArticle(
        provider: String,
        apiKey: String,
        model: String,
        styleSlug: String,
        outputLanguage: String,
        articleText: String,
        sourceCount: Int = 1,
        reasoningEnabled: Boolean = true,
        siteInfoEnabled: Boolean = true,
        siteName: String = "",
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
                    IllegalArgumentException("API Key ${providerLabel(provider)} belum diisi di Pengaturan AI.")
                )
            }
            if (articleText.trim().isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Teks artikel sumber masih kosong.")
                )
            }

            val resolvedModel = model.trim().ifBlank { defaultModelFor(provider) }
            val prompt = AiNewsStyles.buildPrompt(
                articleText = articleText,
                styleSlug = styleSlug,
                outputLanguage = outputLanguage,
                sourceCount = sourceCount,
                images = contentImages,
                siteInfoEnabled = siteInfoEnabled,
                siteName = siteName,
                customStylesJson = customStylesJson
            )

            val rawOutput = when (provider) {
                PROVIDER_OPENAI -> callOpenAiCompatible(OPENAI_ENDPOINT, cleanKey, resolvedModel, prompt, maxTokens = 16384)
                PROVIDER_DEEPSEEK -> callOpenAiCompatible(DEEPSEEK_ENDPOINT, cleanKey, resolvedModel, prompt, maxTokens = 8192)
                PROVIDER_CLAUDE -> callClaude(cleanKey, resolvedModel, prompt)
                else -> callGemini(cleanKey, resolvedModel, prompt, reasoningEnabled = reasoningEnabled)
            }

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

    suspend fun fetchAvailableModels(provider: String, apiKey: String): Result<List<AiModelOption>> =
        withContext(Dispatchers.IO) {
            try {
                val cleanKey = apiKey.trim()
                if (cleanKey.isEmpty()) {
                    return@withContext Result.failure(IllegalArgumentException("Isi API Key terlebih dahulu untuk memuat daftar model."))
                }
                val models = when (provider) {
                    PROVIDER_OPENAI -> fetchOpenAiModels(cleanKey)
                    PROVIDER_CLAUDE -> claudeModelsHardcoded()
                    PROVIDER_DEEPSEEK -> fetchDeepSeekModels(cleanKey)
                    else -> fetchGeminiModels(cleanKey)
                }
                Result.success(models)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun fetchGeminiModels(apiKey: String): List<AiModelOption> {
        val url = "$GEMINI_BASE?pageSize=50"
        val req = Request.Builder().url(url).header("x-goog-api-key", apiKey).get().build()
        val raw = executeGetJson(req, "Gemini Models")
        val arr = JSONObject(raw).optJSONArray("models") ?: error("Tidak ada daftar model dari Gemini.")
        val result = mutableListOf<AiModelOption>()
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
            if (id.isBlank() || !id.contains("gemini", ignoreCase = true) || id.contains("preview", ignoreCase = true)) continue
            result.add(
                AiModelOption(
                    id = id,
                    name = m.optString("displayName").ifBlank { id },
                    outputTokens = m.optInt("outputTokenLimit", 8192)
                )
            )
        }
        return result.sortedWith(compareByDescending<AiModelOption> { modelSortScore(it.id) }.thenByDescending { it.id })
            .ifEmpty { error("Tidak ada model Gemini yang ditemukan.") }
    }

    private fun fetchOpenAiModels(apiKey: String): List<AiModelOption> {
        val req = Request.Builder().url(OPENAI_MODELS_ENDPOINT).header("Authorization", "Bearer $apiKey").get().build()
        val raw = executeGetJson(req, "OpenAI Models")
        val arr = JSONObject(raw).optJSONArray("data") ?: JSONArray()
        val prefixes = listOf("gpt-4", "gpt-3.5", "o1", "o3", "o4")
        val excludeRegex = Regex("""instruct|embedding|tts|whisper|dall-e|search|preview""", RegexOption.IGNORE_CASE)
        val result = mutableListOf<AiModelOption>()
        for (i in 0 until arr.length()) {
            val id = arr.optJSONObject(i)?.optString("id").orEmpty()
            if (id.isBlank()) continue
            if (prefixes.none { id.startsWith(it, ignoreCase = true) }) continue
            if (excludeRegex.containsMatchIn(id)) continue
            result.add(
                AiModelOption(
                    id = id,
                    name = id.replace('-', ' ').uppercase(),
                    outputTokens = if (id.contains("4o", ignoreCase = true)) 16384 else 4096
                )
            )
        }
        return result.sortedByDescending { it.id }.ifEmpty { error("Tidak ada model GPT yang ditemukan.") }
    }

    private fun claudeModelsHardcoded(): List<AiModelOption> = listOf(
        AiModelOption("claude-opus-4-6", "Claude Opus 4.6", 32000),
        AiModelOption("claude-sonnet-4-6", "Claude Sonnet 4.6", 64000),
        AiModelOption("claude-haiku-4-5-20251001", "Claude Haiku 4.5", 16000),
        AiModelOption("claude-3-5-sonnet-20241022", "Claude 3.5 Sonnet", 8096),
        AiModelOption("claude-3-5-haiku-20241022", "Claude 3.5 Haiku", 8096),
        AiModelOption("claude-3-opus-20240229", "Claude 3 Opus", 4096)
    )

    private fun fetchDeepSeekModels(apiKey: String): List<AiModelOption> {
        return try {
            val req = Request.Builder().url(DEEPSEEK_MODELS_ENDPOINT).header("Authorization", "Bearer $apiKey").get().build()
            val raw = executeGetJson(req, "DeepSeek Models")
            val arr = JSONObject(raw).optJSONArray("data") ?: JSONArray()
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val id = arr.optJSONObject(i)?.optString("id").orEmpty()
                    if (id.isBlank() || id.contains("preview", ignoreCase = true)) continue
                    add(AiModelOption(id, id.replace('-', ' ').replaceFirstChar { it.uppercase() }, 8192))
                }
            }
            list.ifEmpty { deepSeekFallback() }
        } catch (_: Exception) {
            deepSeekFallback()
        }
    }

    private fun deepSeekFallback() = listOf(
        AiModelOption("deepseek-chat", "DeepSeek Chat (V3)", 8192),
        AiModelOption("deepseek-reasoner", "DeepSeek Reasoner (R1)", 8192)
    )

    private fun modelSortScore(id: String): Int {
        val lower = id.lowercase()
        var score = 0
        Regex("""(\d+\.\d+)""").find(lower)?.groupValues?.get(1)?.toDoubleOrNull()?.let { score += (it * 10).toInt() }
        if (lower.contains("flash")) score += 5
        if (lower.contains("pro")) score += 3
        if (lower.contains("nano")) score -= 2
        if (lower.contains("exp")) score -= 1
        return score
    }

    private fun callGemini(apiKey: String, model: String, prompt: String, reasoningEnabled: Boolean): String {
        val url = "$GEMINI_BASE/$model:generateContent"
        val lowerModel = model.lowercase()
        val genConfig = when {
            reasoningEnabled && lowerModel.contains("gemini-3") -> {
                JSONObject()
                    .put("thinkingConfig", JSONObject().put("thinkingLevel", "high"))
                    .put("maxOutputTokens", 32768)
            }
            reasoningEnabled && lowerModel.contains("gemini-2.5") -> {
                JSONObject()
                    .put("thinkingConfig", JSONObject().put("thinkingBudget", 2048))
                    .put("maxOutputTokens", 32768)
            }
            else -> {
                JSONObject()
                    .put("temperature", 0.75)
                    .put("topP", 0.95)
                    .put("maxOutputTokens", 32768)
            }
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
            ?: error("Respons Gemini tidak berisi teks (finishReason: ${finishReason.ifBlank { "unknown" }}).")
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            sb.append(parts.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString().trim().ifBlank {
            error("Respons Gemini kosong.")
        }
    }

    private fun callOpenAiCompatible(
        endpoint: String,
        apiKey: String,
        model: String,
        prompt: String,
        maxTokens: Int
    ): String {
        val body = JSONObject()
            .put("model", model)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", "You are a professional article editor and writer."))
                    .put(JSONObject().put("role", "user").put("content", prompt))
            )
            .put("temperature", 0.75)
            .put("max_tokens", maxTokens)
            .toString()

        val raw = postJson(
            endpoint,
            mapOf(
                "Content-Type" to "application/json",
                "Authorization" to "Bearer $apiKey"
            ),
            body,
            "OpenAI/DeepSeek"
        )
        val json = JSONObject(raw)
        val content = json.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            .orEmpty()
            .trim()
        if (content.isBlank()) {
            val apiMsg = json.optJSONObject("error")?.optString("message").orEmpty()
            error(apiMsg.ifBlank { "Format respons OpenAI/DeepSeek tidak dikenali." })
        }
        return content
    }

    private fun callClaude(apiKey: String, model: String, prompt: String): String {
        val body = JSONObject()
            .put("model", model)
            .put("max_tokens", 16384)
            .put(
                "messages",
                JSONArray().put(
                    JSONObject().put("role", "user").put("content", prompt)
                )
            )
            .toString()

        val raw = postJson(
            CLAUDE_ENDPOINT,
            mapOf(
                "Content-Type" to "application/json",
                "x-api-key" to apiKey,
                "anthropic-version" to CLAUDE_VERSION
            ),
            body,
            "Claude"
        )
        val json = JSONObject(raw)
        val contentArray = json.optJSONArray("content")
        val contentSb = StringBuilder()
        if (contentArray != null) {
            for (i in 0 until contentArray.length()) {
                val block = contentArray.optJSONObject(i) ?: continue
                val blockType = block.optString("type")
                if (blockType.isEmpty() || blockType == "text") {
                    val text = block.optString("text")
                    if (text.isNotEmpty()) {
                        if (contentSb.isNotEmpty()) contentSb.append("\n")
                        contentSb.append(text)
                    }
                }
            }
        }
        val content = contentSb.toString().trim()
        if (content.isBlank()) {
            val apiMsg = json.optJSONObject("error")?.optString("message").orEmpty()
            error(apiMsg.ifBlank { "Format respons Claude tidak dikenali." })
        }
        return content
    }

    private fun executeGetJson(request: Request, label: String): String {
        return client.newCall(request).execute().use { response ->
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
            return Result.failure(IllegalStateException("AI mengembalikan respons kosong."))
        }
        val newlineIdx = trimmed.indexOf('\n')
        val rawTitle = if (newlineIdx == -1) trimmed else trimmed.substring(0, newlineIdx)
        val rawBody = if (newlineIdx == -1) "" else trimmed.substring(newlineIdx + 1).trim()

        val compactBodyLen = rawBody.replace(Regex("""\s+"""), " ").trim().length
        if (compactBodyLen < MIN_BODY_CHARS) {
            return Result.failure(
                IllegalStateException(
                    "Isi artikel dari AI kosong atau terlalu pendek ($compactBodyLen karakter). Draf tidak dibuat — silakan coba lagi."
                )
            )
        }

        val cleanTitle = rawTitle
            .replace(Regex("""^#{1,6}\s*"""), "")
            .replace(Regex("""^(?:title|judul)\s*:\s*""", RegexOption.IGNORE_CASE), "")
            .trim(' ', '\t', '\r', '\n', '*', '_', '"')
            .ifBlank { "Artikel Tanpa Judul" }

        // Konversi markdown ke HTML terlebih dahulu.
        var html = HtmlFormatter.plainTextToHtml(rawBody)

        // Ganti marker [[GAMBAR:N]] (termasuk yang terbungkus <p>...</p>) dengan <figure><img><figcaption>.
        val usedIndices = mutableSetOf<Int>()
        html = html.replace(Regex("""<p>\s*\[\[GAMBAR:(\d+)]]\s*</p>""", RegexOption.IGNORE_CASE)) { m ->
            val idx = m.groupValues[1].toIntOrNull() ?: return@replace ""
            if (idx !in 1..contentImages.size || !usedIndices.add(idx)) return@replace ""
            buildFigureHtml(contentImages[idx - 1], cleanTitle)
        }
        html = imageMarkerRegex.replace(html) { m ->
            val idx = m.groupValues[1].toIntOrNull() ?: return@replace ""
            if (idx !in 1..contentImages.size || !usedIndices.add(idx)) return@replace ""
            buildFigureHtml(contentImages[idx - 1], cleanTitle)
        }

        // Sisipkan gambar utama (Featured Image) di awal artikel Blogger jika ditemukan.
        if (mainImageUrl.isNotBlank()) {
            val hero = ScrapedImageRef(
                src = mainImageUrl,
                alt = cleanTitle,
                credit = mainImageCredit,
                sourceUrl = mainImageSourceUrl
            )
            html = buildFigureHtml(hero, cleanTitle) + "\n\n" + html
        }

        // Tambahkan tautan sumber artikel di bagian bawah jika diaktifkan.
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
