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

data class AiComposedArticle(
    val title: String,
    val htmlContent: String,
    val styleSlug: String,
    val usedPrompt: String
)

object AiComposerClient {
    const val PROVIDER_GEMINI = "gemini"
    const val PROVIDER_OPENAI = "openai"
    const val PROVIDER_CLAUDE = "claude"
    const val PROVIDER_DEEPSEEK = "deepseek"

    private const val GEMINI_BASE = "https://generativelanguage.googleapis.com/v1beta/models"
    private const val OPENAI_ENDPOINT = "https://api.openai.com/v1/chat/completions"
    private const val CLAUDE_ENDPOINT = "https://api.anthropic.com/v1/messages"
    private const val CLAUDE_VERSION = "2023-06-01"
    private const val DEEPSEEK_ENDPOINT = "https://api.deepseek.com/chat/completions"
    private const val MIN_BODY_CHARS = 100

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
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

    suspend fun rewriteArticle(
        provider: String,
        apiKey: String,
        model: String,
        styleSlug: String,
        outputLanguage: String,
        articleText: String,
        sourceCount: Int = 1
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
                sourceCount = sourceCount
            )

            val rawOutput = when (provider) {
                PROVIDER_OPENAI -> callOpenAiCompatible(OPENAI_ENDPOINT, cleanKey, resolvedModel, prompt, maxTokens = 16384)
                PROVIDER_DEEPSEEK -> callOpenAiCompatible(DEEPSEEK_ENDPOINT, cleanKey, resolvedModel, prompt, maxTokens = 8192)
                PROVIDER_CLAUDE -> callClaude(cleanKey, resolvedModel, prompt)
                else -> callGemini(cleanKey, resolvedModel, prompt)
            }

            extractResult(rawOutput, styleSlug, prompt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun callGemini(apiKey: String, model: String, prompt: String): String {
        val url = "$GEMINI_BASE/$model:generateContent"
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
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.75)
                    .put("topP", 0.95)
                    .put("maxOutputTokens", 16384)
            )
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
        usedPrompt: String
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

        val html = HtmlFormatter.plainTextToHtml(rawBody)
        return Result.success(
            AiComposedArticle(
                title = cleanTitle,
                htmlContent = html,
                styleSlug = styleSlug,
                usedPrompt = usedPrompt
            )
        )
    }
}
