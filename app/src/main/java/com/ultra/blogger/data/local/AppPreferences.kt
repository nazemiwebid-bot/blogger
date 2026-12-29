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
import com.ultra.blogger.util.ThinkingLevel
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "blogger_studio_prefs")

data class AiComposerSettings(
    val geminiApiKey: String = "",
    val geminiModel: String = "",
    val thinkingLevel: String = ThinkingLevel.MEDIUM.apiValue
) {
    fun activeApiKey(): String = geminiApiKey

    fun activeModel(): String = geminiModel

    fun resolvedThinkingLevel(): ThinkingLevel = ThinkingLevel.fromRaw(thinkingLevel)

    fun toBackupJson(): String {
        return JSONObject()
            .put("format", "ultra_blogger_ai_backup")
            .put("version", 2)
            .put("provider", "gemini")
            .put("geminiApiKey", geminiApiKey)
            .put("geminiModel", geminiModel)
            .put("thinkingLevel", resolvedThinkingLevel().apiValue)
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
                        thinkingLevel = resolvedThinking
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
        prefs[SELECTED_BLOG_ID]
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
            thinkingLevel = resolvedThinking
        )
    }

    suspend fun saveAiComposerSettings(settings: AiComposerSettings) {
        context.dataStore.edit { prefs ->
            prefs[AI_KEY_GEMINI] = settings.geminiApiKey
            prefs[AI_MODEL] = settings.geminiModel
            prefs[AI_MODEL_GEMINI] = settings.geminiModel
            prefs[AI_THINKING_LEVEL] = settings.resolvedThinkingLevel().apiValue
            prefs.remove(LEGACY_AI_REASONING_ENABLED)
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


    suspend fun saveSelectedBlogId(blogId: String) {
        context.dataStore.edit { prefs ->
            prefs[SELECTED_BLOG_ID] = blogId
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
