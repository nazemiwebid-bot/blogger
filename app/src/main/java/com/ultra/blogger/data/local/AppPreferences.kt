package com.ultra.blogger.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import com.ultra.blogger.util.AiImageModule
import com.ultra.blogger.util.AiWriterTools
import com.ultra.blogger.util.ThinkingLevel
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "blogger_studio_prefs")

data class AiComposerSettings(
    val geminiApiKey: String = "",
    val geminiModel: String = "",
    val thinkingLevel: String = ThinkingLevel.MEDIUM.apiValue,
    // Default form AI Penulis
    val defaultWriterTone: String = AiWriterTools.DEFAULT_TONE,
    val defaultWriterGoal: String = AiWriterTools.DEFAULT_GOAL,
    val defaultWriterPov: String = AiWriterTools.DEFAULT_POV,
    val defaultWriterFormality: String = AiWriterTools.DEFAULT_FORMALITY,
    val defaultWriterLength: String = AiWriterTools.DEFAULT_LENGTH,
    val defaultWriterStructure: String = AiWriterTools.DEFAULT_STRUCTURE,
    val defaultWriterCta: String = AiWriterTools.DEFAULT_CTA,
    val defaultWriterExamples: String = AiWriterTools.DEFAULT_EXAMPLES,
    val defaultWriterLanguage: String = "Indonesia",
    val defaultWriterAudience: String = "",
    val writerPromptTemplate: String = "",
    // Default form AI Gambar
    val defaultImageModule: String = AiImageModule.BOTH.id,
    val defaultImageMaxCount: Int = 5,
    val defaultImageAltLanguage: String = "Indonesia"
) {
    fun activeApiKey(): String = geminiApiKey

    fun activeModel(): String = geminiModel

    fun resolvedThinkingLevel(): ThinkingLevel = ThinkingLevel.fromRaw(thinkingLevel)

    fun resolvedImageModule(): AiImageModule =
        AiImageModule.entries.firstOrNull { it.id == defaultImageModule }
            ?: AiImageModule.BOTH

    fun toBackupJson(): String {
        return JSONObject()
            .put("format", "ultra_blogger_ai_backup")
            .put("version", 3)
            .put("provider", "gemini")
            .put("geminiApiKey", geminiApiKey)
            .put("geminiModel", geminiModel)
            .put("thinkingLevel", resolvedThinkingLevel().apiValue)
            .put("defaultWriterTone", defaultWriterTone)
            .put("defaultWriterGoal", defaultWriterGoal)
            .put("defaultWriterPov", defaultWriterPov)
            .put("defaultWriterFormality", defaultWriterFormality)
            .put("defaultWriterLength", defaultWriterLength)
            .put("defaultWriterStructure", defaultWriterStructure)
            .put("defaultWriterCta", defaultWriterCta)
            .put("defaultWriterExamples", defaultWriterExamples)
            .put("defaultWriterLanguage", defaultWriterLanguage)
            .put("defaultWriterAudience", defaultWriterAudience)
            .put("writerPromptTemplate", writerPromptTemplate)
            .put("defaultImageModule", resolvedImageModule().id)
            .put("defaultImageMaxCount", defaultImageMaxCount.coerceIn(1, 15))
            .put("defaultImageAltLanguage", defaultImageAltLanguage)
            .toString(2)
    }

    companion object {
        private val LEGACY_GEMINI_REGEX = Regex("""^gemini-([12])(?:[.\-]|$)""", RegexOption.IGNORE_CASE)

        internal fun sanitizeLegacyGeminiModel(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            return if (LEGACY_GEMINI_REGEX.containsMatchIn(trimmed)) "" else trimmed
        }

        fun fromBackupJson(rawJson: String): Result<AiComposerSettings> {
            return try {
                val obj = JSONObject(rawJson.trim())
                val format = obj.optString("format")
                if (format.isNotBlank() && format != "ultra_blogger_ai_backup") {
                    return Result.failure(IllegalArgumentException("Format file cadangan tidak dikenali."))
                }
                val resolvedGeminiModel = sanitizeLegacyGeminiModel(
                    obj.optString("geminiModel").ifBlank { obj.optString("model") }
                )
                val resolvedThinking = if (obj.has("thinkingLevel")) {
                    ThinkingLevel.fromRaw(obj.optString("thinkingLevel")).apiValue
                } else if (obj.has("reasoningEnabled")) {
                    ThinkingLevel.fromLegacyReasoning(obj.optBoolean("reasoningEnabled", false)).apiValue
                } else {
                    ThinkingLevel.MEDIUM.apiValue
                }
                Result.success(
                    AiComposerSettings(
                        geminiApiKey = obj.optString("geminiApiKey"),
                        geminiModel = resolvedGeminiModel,
                        thinkingLevel = resolvedThinking,
                        defaultWriterTone = obj.optString("defaultWriterTone").ifBlank { AiWriterTools.DEFAULT_TONE },
                        defaultWriterGoal = obj.optString("defaultWriterGoal").ifBlank { AiWriterTools.DEFAULT_GOAL },
                        defaultWriterPov = obj.optString("defaultWriterPov").ifBlank { AiWriterTools.DEFAULT_POV },
                        defaultWriterFormality = obj.optString("defaultWriterFormality").ifBlank { AiWriterTools.DEFAULT_FORMALITY },
                        defaultWriterLength = obj.optString("defaultWriterLength").ifBlank { AiWriterTools.DEFAULT_LENGTH },
                        defaultWriterStructure = obj.optString("defaultWriterStructure").ifBlank { AiWriterTools.DEFAULT_STRUCTURE },
                        defaultWriterCta = obj.optString("defaultWriterCta").ifBlank { AiWriterTools.DEFAULT_CTA },
                        defaultWriterExamples = obj.optString("defaultWriterExamples").ifBlank { AiWriterTools.DEFAULT_EXAMPLES },
                        defaultWriterLanguage = obj.optString("defaultWriterLanguage").ifBlank { "Indonesia" },
                        defaultWriterAudience = obj.optString("defaultWriterAudience"),
                        writerPromptTemplate = obj.optString("writerPromptTemplate"),
                        defaultImageModule = obj.optString("defaultImageModule").ifBlank { AiImageModule.BOTH.id },
                        defaultImageMaxCount = obj.optInt("defaultImageMaxCount", 5).coerceIn(1, 15),
                        defaultImageAltLanguage = obj.optString("defaultImageAltLanguage").ifBlank { "Indonesia" }
                    )
                )
            } catch (e: Exception) {
                Result.failure(IllegalArgumentException("File JSON tidak valid: ${e.message ?: "gagal dibaca"}"))
            }
        }
    }
}

data class LocalDraft(
    val blogId: String = "",
    val title: String,
    val content: String,
    val labelsText: String,
    val isPage: Boolean,
    val editingId: String?,
    val savedAtMs: Long
)

class AppPreferences(private val context: Context) {
    private val syncPrefs = context.getSharedPreferences("blogger_sync_prefs", Context.MODE_PRIVATE)

    companion object {
        val SELECTED_BLOG_ID = stringPreferencesKey("selected_blog_id")
        val AUTO_LOGIN_ENABLED = booleanPreferencesKey("auto_login_enabled")
        val DRIVE_MEDIA_FOLDER_ID = stringPreferencesKey("drive_media_folder_id")
        val ACTIVE_SECTION = intPreferencesKey("active_section")
        val POST_SORT_ORDER = stringPreferencesKey("post_sort_order")

        val AI_KEY_GEMINI = stringPreferencesKey("ai_key_gemini")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_MODEL_GEMINI = stringPreferencesKey("ai_model_gemini")
        val AI_THINKING_LEVEL = stringPreferencesKey("ai_thinking_level")
        private val LEGACY_AI_REASONING_ENABLED = booleanPreferencesKey("ai_reasoning_enabled")
        val AI_CACHED_MODELS_JSON = stringPreferencesKey("ai_cached_models_json")

        val AI_DEF_WRITER_TONE = stringPreferencesKey("ai_def_writer_tone")
        val AI_DEF_WRITER_GOAL = stringPreferencesKey("ai_def_writer_goal")
        val AI_DEF_WRITER_POV = stringPreferencesKey("ai_def_writer_pov")
        val AI_DEF_WRITER_FORMALITY = stringPreferencesKey("ai_def_writer_formality")
        val AI_DEF_WRITER_LENGTH = stringPreferencesKey("ai_def_writer_length")
        val AI_DEF_WRITER_STRUCTURE = stringPreferencesKey("ai_def_writer_structure")
        val AI_DEF_WRITER_CTA = stringPreferencesKey("ai_def_writer_cta")
        val AI_DEF_WRITER_EXAMPLES = stringPreferencesKey("ai_def_writer_examples")
        val AI_DEF_WRITER_LANGUAGE = stringPreferencesKey("ai_def_writer_language")
        val AI_DEF_WRITER_AUDIENCE = stringPreferencesKey("ai_def_writer_audience")
        val AI_WRITER_PROMPT_TEMPLATE = stringPreferencesKey("ai_writer_prompt_template")

        val AI_DEF_IMAGE_MODULE = stringPreferencesKey("ai_def_image_module")
        val AI_DEF_IMAGE_MAX_COUNT = intPreferencesKey("ai_def_image_max_count")
        val AI_DEF_IMAGE_ALT_LANGUAGE = stringPreferencesKey("ai_def_image_alt_language")

        // Kunci lama yang tidak lagi dipakai — dibersihkan saat sesi diperbarui/logout.
        private val LEGACY_LAST_ACCESS_TOKEN = stringPreferencesKey("last_access_token")
        private val LEGACY_TOKEN_SAVED_AT_MS = longPreferencesKey("token_saved_at_ms")
        private val LEGACY_UPLOAD_PROVIDER = stringPreferencesKey("upload_provider")
        private val LEGACY_CLOUDINARY_CLOUD_NAME = stringPreferencesKey("cloudinary_cloud_name")
        private val LEGACY_CLOUDINARY_UPLOAD_PRESET = stringPreferencesKey("cloudinary_upload_preset")
        private val LEGACY_IMGUR_CLIENT_ID = stringPreferencesKey("imgur_client_id")

        val DRAFT_TITLE = stringPreferencesKey("draft_title")
        val DRAFT_CONTENT = stringPreferencesKey("draft_content")
        val DRAFT_LABELS = stringPreferencesKey("draft_labels")
        val DRAFT_IS_PAGE = booleanPreferencesKey("draft_is_page")
        val DRAFT_EDITING_ID = stringPreferencesKey("draft_editing_id")
        val DRAFT_SAVED_AT_MS = longPreferencesKey("draft_saved_at_ms")
        val DRAFT_BLOG_ID = stringPreferencesKey("draft_blog_id")
    }

    val selectedBlogId: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[SELECTED_BLOG_ID]?.takeIf { it.isNotBlank() }
            ?: syncPrefs.getString("selected_blog_id", null)?.takeIf { it.isNotBlank() }
    }

    fun getSelectedBlogIdSync(): String? {
        return syncPrefs.getString("selected_blog_id", null)?.takeIf { it.isNotBlank() }
    }

    val autoLoginEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[AUTO_LOGIN_ENABLED] ?: false
    }

    suspend fun getDriveMediaFolderId(): String? {
        return context.dataStore.data.firstOrNull()?.get(DRIVE_MEDIA_FOLDER_ID)
    }

    suspend fun saveDriveMediaFolderId(folderId: String) {
        context.dataStore.edit { prefs ->
            prefs[DRIVE_MEDIA_FOLDER_ID] = folderId
        }
    }

    suspend fun getActiveSection(): Int {
        return context.dataStore.data.firstOrNull()?.get(ACTIVE_SECTION) ?: 0
    }

    suspend fun saveActiveSection(section: Int) {
        context.dataStore.edit { prefs ->
            prefs[ACTIVE_SECTION] = section
        }
    }

    suspend fun getPostSortOrder(): String {
        val raw = context.dataStore.data.firstOrNull()?.get(POST_SORT_ORDER)
        return if (raw == "PUBLISHED") "PUBLISHED" else "UPDATED"
    }

    suspend fun savePostSortOrder(order: String) {
        val safe = if (order == "PUBLISHED") "PUBLISHED" else "UPDATED"
        context.dataStore.edit { prefs ->
            prefs[POST_SORT_ORDER] = safe
        }
    }

    suspend fun getAiComposerSettings(): AiComposerSettings {
        val p = context.dataStore.data.firstOrNull() ?: return AiComposerSettings()
        val savedThinking = p[AI_THINKING_LEVEL]
        val resolvedThinking = if (!savedThinking.isNullOrBlank()) {
            ThinkingLevel.fromRaw(savedThinking).apiValue
        } else {
            val legacyBool = p[LEGACY_AI_REASONING_ENABLED]
            if (legacyBool != null) ThinkingLevel.fromLegacyReasoning(legacyBool).apiValue
            else ThinkingLevel.MEDIUM.apiValue
        }
        return AiComposerSettings(
            geminiApiKey = p[AI_KEY_GEMINI].orEmpty(),
            geminiModel = AiComposerSettings.sanitizeLegacyGeminiModel(p[AI_MODEL_GEMINI].orEmpty().ifBlank { p[AI_MODEL].orEmpty() }),
            thinkingLevel = resolvedThinking,
            defaultWriterTone = p[AI_DEF_WRITER_TONE].orEmpty().ifBlank { AiWriterTools.DEFAULT_TONE },
            defaultWriterGoal = p[AI_DEF_WRITER_GOAL].orEmpty().ifBlank { AiWriterTools.DEFAULT_GOAL },
            defaultWriterPov = p[AI_DEF_WRITER_POV].orEmpty().ifBlank { AiWriterTools.DEFAULT_POV },
            defaultWriterFormality = p[AI_DEF_WRITER_FORMALITY].orEmpty().ifBlank { AiWriterTools.DEFAULT_FORMALITY },
            defaultWriterLength = p[AI_DEF_WRITER_LENGTH].orEmpty().ifBlank { AiWriterTools.DEFAULT_LENGTH },
            defaultWriterStructure = p[AI_DEF_WRITER_STRUCTURE].orEmpty().ifBlank { AiWriterTools.DEFAULT_STRUCTURE },
            defaultWriterCta = p[AI_DEF_WRITER_CTA].orEmpty().ifBlank { AiWriterTools.DEFAULT_CTA },
            defaultWriterExamples = p[AI_DEF_WRITER_EXAMPLES].orEmpty().ifBlank { AiWriterTools.DEFAULT_EXAMPLES },
            defaultWriterLanguage = p[AI_DEF_WRITER_LANGUAGE].orEmpty().ifBlank { "Indonesia" },
            defaultWriterAudience = p[AI_DEF_WRITER_AUDIENCE].orEmpty(),
            writerPromptTemplate = p[AI_WRITER_PROMPT_TEMPLATE].orEmpty(),
            defaultImageModule = p[AI_DEF_IMAGE_MODULE].orEmpty().ifBlank { AiImageModule.BOTH.id },
            defaultImageMaxCount = (p[AI_DEF_IMAGE_MAX_COUNT] ?: 5).coerceIn(1, 15),
            defaultImageAltLanguage = p[AI_DEF_IMAGE_ALT_LANGUAGE].orEmpty().ifBlank { "Indonesia" }
        )
    }

    suspend fun saveAiComposerSettings(settings: AiComposerSettings) {
        context.dataStore.edit { prefs ->
            prefs[AI_KEY_GEMINI] = settings.geminiApiKey
            prefs[AI_MODEL] = settings.geminiModel
            prefs[AI_MODEL_GEMINI] = settings.geminiModel
            prefs[AI_THINKING_LEVEL] = settings.resolvedThinkingLevel().apiValue
            prefs.remove(LEGACY_AI_REASONING_ENABLED)

            prefs[AI_DEF_WRITER_TONE] = settings.defaultWriterTone
            prefs[AI_DEF_WRITER_GOAL] = settings.defaultWriterGoal
            prefs[AI_DEF_WRITER_POV] = settings.defaultWriterPov
            prefs[AI_DEF_WRITER_FORMALITY] = settings.defaultWriterFormality
            prefs[AI_DEF_WRITER_LENGTH] = settings.defaultWriterLength
            prefs[AI_DEF_WRITER_STRUCTURE] = settings.defaultWriterStructure
            prefs[AI_DEF_WRITER_CTA] = settings.defaultWriterCta
            prefs[AI_DEF_WRITER_EXAMPLES] = settings.defaultWriterExamples
            prefs[AI_DEF_WRITER_LANGUAGE] = settings.defaultWriterLanguage.trim().ifBlank { "Indonesia" }
            prefs[AI_DEF_WRITER_AUDIENCE] = settings.defaultWriterAudience.trim()
            prefs[AI_WRITER_PROMPT_TEMPLATE] = settings.writerPromptTemplate

            prefs[AI_DEF_IMAGE_MODULE] = settings.resolvedImageModule().id
            prefs[AI_DEF_IMAGE_MAX_COUNT] = settings.defaultImageMaxCount.coerceIn(1, 15)
            prefs[AI_DEF_IMAGE_ALT_LANGUAGE] = settings.defaultImageAltLanguage.trim().ifBlank { "Indonesia" }
        }
    }

    suspend fun getCachedAiModelsJson(): String {
        return context.dataStore.data.firstOrNull()?.get(AI_CACHED_MODELS_JSON).orEmpty()
    }

    suspend fun saveCachedAiModelsJson(json: String) {
        context.dataStore.edit { prefs ->
            prefs[AI_CACHED_MODELS_JSON] = json
        }
    }


    fun saveSelectedBlogIdSync(blogId: String) {
        syncPrefs.edit().putString("selected_blog_id", blogId.trim()).commit()
    }

    suspend fun saveSelectedBlogId(blogId: String) {
        val clean = blogId.trim()
        syncPrefs.edit().putString("selected_blog_id", clean).commit()
        context.dataStore.edit { prefs ->
            prefs[SELECTED_BLOG_ID] = clean
        }
    }

    suspend fun setAutoLoginEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[AUTO_LOGIN_ENABLED] = enabled
            removeLegacyKeys(prefs)
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs[AUTO_LOGIN_ENABLED] = false
            prefs.remove(SELECTED_BLOG_ID)
            syncPrefs.edit().remove("selected_blog_id").commit()
            prefs.remove(DRIVE_MEDIA_FOLDER_ID)
            prefs.remove(ACTIVE_SECTION)
            prefs.remove(DRAFT_TITLE)
            prefs.remove(DRAFT_CONTENT)
            prefs.remove(DRAFT_LABELS)
            prefs.remove(DRAFT_IS_PAGE)
            prefs.remove(DRAFT_EDITING_ID)
            prefs.remove(DRAFT_SAVED_AT_MS)
            removeLegacyKeys(prefs)
        }
    }

    private fun removeLegacyKeys(prefs: androidx.datastore.preferences.core.MutablePreferences) {
        prefs.remove(LEGACY_LAST_ACCESS_TOKEN)
        prefs.remove(LEGACY_TOKEN_SAVED_AT_MS)
        prefs.remove(LEGACY_UPLOAD_PROVIDER)
        prefs.remove(LEGACY_CLOUDINARY_CLOUD_NAME)
        prefs.remove(LEGACY_CLOUDINARY_UPLOAD_PRESET)
        prefs.remove(LEGACY_IMGUR_CLIENT_ID)
    }

    suspend fun saveLocalDraft(
        blogId: String,
        title: String,
        content: String,
        labelsText: String,
        isPage: Boolean,
        editingId: String?
    ) {
        context.dataStore.edit { prefs ->
            if (blogId.isBlank()) {
                prefs.remove(DRAFT_BLOG_ID)
            } else {
                prefs[DRAFT_BLOG_ID] = blogId
            }
            prefs[DRAFT_TITLE] = title
            prefs[DRAFT_CONTENT] = content
            prefs[DRAFT_LABELS] = labelsText
            prefs[DRAFT_IS_PAGE] = isPage
            if (editingId.isNullOrBlank()) {
                prefs.remove(DRAFT_EDITING_ID)
            } else {
                prefs[DRAFT_EDITING_ID] = editingId
            }
            prefs[DRAFT_SAVED_AT_MS] = System.currentTimeMillis()
        }
    }

    suspend fun getLocalDraft(): LocalDraft? {
        val prefs = context.dataStore.data.firstOrNull() ?: return null
        val savedAt = prefs[DRAFT_SAVED_AT_MS] ?: 0L
        val title = prefs[DRAFT_TITLE] ?: ""
        val content = prefs[DRAFT_CONTENT] ?: ""
        if (savedAt == 0L || (title.isBlank() && content.isBlank())) return null
        return LocalDraft(
            blogId = prefs[DRAFT_BLOG_ID] ?: "",
            title = title,
            content = content,
            labelsText = prefs[DRAFT_LABELS] ?: "",
            isPage = prefs[DRAFT_IS_PAGE] ?: false,
            editingId = prefs[DRAFT_EDITING_ID],
            savedAtMs = savedAt
        )
    }

    suspend fun clearLocalDraft() {
        context.dataStore.edit { prefs ->
            prefs.remove(DRAFT_TITLE)
            prefs.remove(DRAFT_CONTENT)
            prefs.remove(DRAFT_LABELS)
            prefs.remove(DRAFT_IS_PAGE)
            prefs.remove(DRAFT_EDITING_ID)
            prefs.remove(DRAFT_SAVED_AT_MS)
            prefs.remove(DRAFT_BLOG_ID)
        }
    }

}
