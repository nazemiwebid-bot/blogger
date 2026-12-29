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

data class EditorAiResult(
    val action: EditorAiAction,
    val htmlContent: String,
    val plainText: String,
    val titleSuggestions: List<String> = emptyList(),
    val usedPrompt: String
)

object AiComposerClient {
    const val PROVIDER_GEMINI = "gemini"
    const val DEFAULT_MODEL = "gemini-3.5-flash"

    private const val GEMINI_BASE = "https://generativelanguage.googleapis.com/v1beta/models"
    private const val MIN_BODY_CHARS = 100

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val geminiVersionRegex = Regex("""gemini-(\d+)(?:\.(\d+))?""", RegexOption.IGNORE_CASE)
    private val nonTextModelRegex = Regex(
        """\b(?:tts|image|imagen|audio|video|veo|lyria|embed|embedding|live|native-audio|dialog|speech|transcribe|robotics|computer-?use|aqa|gemma|learnlm|translate|whisper|music|exp|experimental)\b""",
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

    suspend fun runEditorAction(
        apiKey: String,
        model: String,
        action: EditorAiAction,
        currentTitle: String = "",
        sourceText: String,
        thinkingLevel: ThinkingLevel = ThinkingLevel.MEDIUM,
        targetLanguage: String = "",
        targetTone: String = "",
        customInstruction: String = ""
    ): Result<EditorAiResult> = withContext(Dispatchers.IO) {
        try {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("API Key Google Gemini belum diisi di Pengaturan AI.")
                )
            }
            if (currentTitle.trim().isEmpty() && sourceText.trim().isEmpty() && customInstruction.trim().isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Judul dan isi editor masih kosong. Tulis dulu atau isi instruksi tambahan.")
                )
            }

            val resolvedModel = model.trim().ifBlank { DEFAULT_MODEL }
            val prompt = EditorAiTools.buildPrompt(
                action = action,
                currentTitle = currentTitle,
                sourceText = sourceText,
                targetLanguage = targetLanguage,
                targetTone = targetTone,
                customInstruction = customInstruction
            )

            val rawOutput = callGemini(
                apiKey = cleanKey,
                model = resolvedModel,
                prompt = prompt,
                thinkingLevel = thinkingLevel
            )
            extractEditorResult(action = action, fullText = rawOutput, usedPrompt = prompt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun runWriterAction(
        apiKey: String,
        model: String,
        request: AiWriterRequest,
        thinkingLevel: ThinkingLevel = ThinkingLevel.MEDIUM,
        customPromptTemplate: String = ""
    ): Result<EditorAiResult> = withContext(Dispatchers.IO) {
        try {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("API Key Google Gemini belum diisi di Pengaturan AI.")
                )
            }
            if (request.topic.trim().isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Topik utama wajib diisi untuk AI Penulis.")
                )
            }
            val resolvedModel = model.trim().ifBlank { DEFAULT_MODEL }
            val prompt = AiWriterTools.buildPrompt(request, customPromptTemplate)
            val rawOutput = callGemini(
                apiKey = cleanKey,
                model = resolvedModel,
                prompt = prompt,
                thinkingLevel = thinkingLevel
            )
            extractEditorResult(
                action = EditorAiAction.CUSTOM,
                fullText = rawOutput,
                usedPrompt = prompt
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

    private fun callGemini(apiKey: String, model: String, prompt: String, thinkingLevel: ThinkingLevel): String {
        val url = "$GEMINI_BASE/$model:generateContent"
        val major = parseGeminiMajorVersion(model) ?: 0
        val genConfig = if (major >= 3) {
            JSONObject()
                .put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel.apiValue))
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
                    "Batas token habis sebelum jawaban selesai (MAX_TOKENS). Coba turunkan Penalaran ke Low atau pilih model lebih ringan."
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
                error("Batas token habis saat proses berpikir (MAX_TOKENS). Coba turunkan Penalaran ke Low atau pilih model lebih ringan.")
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

    suspend fun suggestTopics(
        apiKey: String,
        model: String,
        keyword: String,
        contentType: String = "Umum",
        language: String = "Indonesia",
        goal: String = "",
        thinkingLevel: ThinkingLevel = ThinkingLevel.MEDIUM
    ): Result<List<AiTopicSuggestion>> = withContext(Dispatchers.IO) {
        try {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("API Key Google Gemini belum diisi di Pengaturan AI.")
                )
            }
            if (keyword.trim().isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Kata kunci wajib diisi untuk saran topik.")
                )
            }
            val resolvedModel = model.trim().ifBlank { DEFAULT_MODEL }
            val prompt = AiWriterTools.buildTopicSuggestionsPrompt(
                keyword = keyword,
                contentType = contentType,
                language = language,
                goal = goal
            )
            val rawOutput = callGemini(
                apiKey = cleanKey,
                model = resolvedModel,
                prompt = prompt,
                thinkingLevel = thinkingLevel
            )
            val topics = AiWriterTools.parseTopicSuggestions(rawOutput)
            if (topics.isEmpty()) {
                Result.failure(IllegalStateException("Respons AI untuk saran topik tidak valid."))
            } else {
                Result.success(topics)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun suggestKeywords(
        apiKey: String,
        model: String,
        keyword: String,
        language: String = "Indonesia",
        thinkingLevel: ThinkingLevel = ThinkingLevel.MEDIUM
    ): Result<List<AiKeywordSuggestion>> = withContext(Dispatchers.IO) {
        try {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("API Key Google Gemini belum diisi di Pengaturan AI.")
                )
            }
            if (keyword.trim().isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Kata kunci wajib diisi untuk saran kata kunci.")
                )
            }
            val resolvedModel = model.trim().ifBlank { DEFAULT_MODEL }
            val prompt = AiWriterTools.buildKeywordSuggestionsPrompt(
                keyword = keyword,
                language = language
            )
            val rawOutput = callGemini(
                apiKey = cleanKey,
                model = resolvedModel,
                prompt = prompt,
                thinkingLevel = thinkingLevel
            )
            val keywords = AiWriterTools.parseKeywordSuggestions(rawOutput)
            if (keywords.isEmpty()) {
                Result.failure(IllegalStateException("Respons AI untuk saran kata kunci tidak valid."))
            } else {
                Result.success(keywords)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun runImagePlanner(
        apiKey: String,
        model: String,
        title: String,
        content: String,
        module: AiImageModule = AiImageModule.BOTH,
        maxImages: Int = 5,
        language: String = "Indonesia",
        thinkingLevel: ThinkingLevel = ThinkingLevel.MEDIUM
    ): Result<AiImagePlanResult> = withContext(Dispatchers.IO) {
        try {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("API Key Google Gemini belum diisi di Pengaturan AI.")
                )
            }
            if (title.trim().isEmpty() && content.trim().isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Judul dan isi editor masih kosong. Tulis artikel dulu.")
                )
            }
            val resolvedModel = model.trim().ifBlank { DEFAULT_MODEL }
            val prompt = AiImagePlannerTools.buildPrompt(
                title = title,
                content = content,
                module = module,
                maxImages = maxImages,
                language = language
            )
            val rawOutput = callGemini(
                apiKey = cleanKey,
                model = resolvedModel,
                prompt = prompt,
                thinkingLevel = thinkingLevel
            )
            val parsed = AiImagePlannerTools.parseResult(rawOutput, prompt)
            if (parsed == null) {
                Result.failure(IllegalStateException("Respons AI untuk perintah gambar tidak valid."))
            } else {
                Result.success(parsed)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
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

    private fun extractEditorResult(
        action: EditorAiAction,
        fullText: String,
        usedPrompt: String
    ): Result<EditorAiResult> {
        var trimmed = fullText
            .trim()
            .replace(Regex("""^```(?:html|markdown|md)?\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*```$"""), "")
            .trim()
        val bodyMatch = Regex("""<body\b[^>]*>(.*)</body>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(trimmed)
        if (bodyMatch != null) {
            trimmed = bodyMatch.groupValues[1].trim()
        }
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalStateException("Gemini mengembalikan respons kosong."))
        }

        if (action.isTitleList) {
            val titles = EditorAiTools.parseTitleSuggestions(trimmed)
            if (titles.isEmpty()) {
                return Result.failure(IllegalStateException("Gemini tidak menghasilkan daftar judul."))
            }
            return Result.success(
                EditorAiResult(
                    action = action,
                    htmlContent = "",
                    plainText = titles.joinToString("\n"),
                    titleSuggestions = titles,
                    usedPrompt = usedPrompt
                )
            )
        }

        val html = if (HtmlFormatter.containsHtmlTags(trimmed)) {
            trimmed
        } else {
            HtmlFormatter.plainTextToHtml(trimmed)
        }

        return Result.success(
            EditorAiResult(
                action = action,
                htmlContent = html,
                plainText = trimmed,
                usedPrompt = usedPrompt
            )
        )
    }
}
