package com.ultra.blogger.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "blogger_studio_prefs")

data class AiComposerSettings(
    val provider: String = "gemini",
    val geminiApiKey: String = "",
    val openaiApiKey: String = "",
    val claudeApiKey: String = "",
    val deepseekApiKey: String = "",
    val model: String = "",
    val styleSlug: String = "journalistic",
    val outputLanguage: String = ""
) {
    fun activeApiKey(): String = when (provider) {
        "openai" -> openaiApiKey
        "claude" -> claudeApiKey
        "deepseek" -> deepseekApiKey
        else -> geminiApiKey
    }
}

data class LocalDraft(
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

        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val AI_KEY_GEMINI = stringPreferencesKey("ai_key_gemini")
        val AI_KEY_OPENAI = stringPreferencesKey("ai_key_openai")
        val AI_KEY_CLAUDE = stringPreferencesKey("ai_key_claude")
        val AI_KEY_DEEPSEEK = stringPreferencesKey("ai_key_deepseek")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_STYLE_SLUG = stringPreferencesKey("ai_style_slug")
        val AI_OUTPUT_LANGUAGE = stringPreferencesKey("ai_output_language")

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
        return AiComposerSettings(
            provider = p[AI_PROVIDER] ?: "gemini",
            geminiApiKey = p[AI_KEY_GEMINI].orEmpty(),
            openaiApiKey = p[AI_KEY_OPENAI].orEmpty(),
            claudeApiKey = p[AI_KEY_CLAUDE].orEmpty(),
            deepseekApiKey = p[AI_KEY_DEEPSEEK].orEmpty(),
            model = p[AI_MODEL].orEmpty(),
            styleSlug = p[AI_STYLE_SLUG] ?: "journalistic",
            outputLanguage = p[AI_OUTPUT_LANGUAGE].orEmpty()
        )
    }

    suspend fun saveAiComposerSettings(settings: AiComposerSettings) {
        context.dataStore.edit { prefs ->
            prefs[AI_PROVIDER] = settings.provider
            prefs[AI_KEY_GEMINI] = settings.geminiApiKey
            prefs[AI_KEY_OPENAI] = settings.openaiApiKey
            prefs[AI_KEY_CLAUDE] = settings.claudeApiKey
            prefs[AI_KEY_DEEPSEEK] = settings.deepseekApiKey
            prefs[AI_MODEL] = settings.model
            prefs[AI_STYLE_SLUG] = settings.styleSlug
            prefs[AI_OUTPUT_LANGUAGE] = settings.outputLanguage
        }
    }

    suspend fun saveSelectedBlogId(blogId: String) {
        context.dataStore.edit { prefs ->
            prefs[SELECTED_BLOG_ID] = blogId
        }
    }

    /**
     * Hanya menyimpan flag auto-login tanpa menyimpan access token OAuth plaintext.
     * Sekaligus membersihkan kunci lama (token plaintext, Cloudinary, Imgur).
     */
    suspend fun setAutoLoginEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[AUTO_LOGIN_ENABLED] = enabled
            removeLegacyKeys(prefs)
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs[AUTO_LOGIN_ENABLED] = false
            prefs.remove(DRIVE_MEDIA_FOLDER_ID)
            prefs.remove(ACTIVE_SECTION)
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
        title: String,
        content: String,
        labelsText: String,
        isPage: Boolean,
        editingId: String?
    ) {
        context.dataStore.edit { prefs ->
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
        }
    }
}
