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
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "blogger_studio_prefs")

data class AiComposerSettings(
    val provider: String = "gemini",
    val geminiApiKey: String = "",
    val openaiApiKey: String = "",
    val claudeApiKey: String = "",
    val deepseekApiKey: String = "",
    val geminiModel: String = "",
    val openaiModel: String = "",
    val claudeModel: String = "",
    val deepseekModel: String = "",
    val model: String = "",
    val styleSlug: String = "journalistic",
    val outputLanguage: String = "",
    val reasoningEnabled: Boolean = true,
    val showSourceLinks: Boolean = true,
    val showAiPrompt: Boolean = true,
    val siteInfoEnabled: Boolean = true,
    val siteName: String = "",
    // Scraping pipeline options
    val googleTranslateEnabled: Boolean = false,
    val localCookieEnabled: Boolean = false,
    val localCookie: String = "",
    val scraperApiEnabled: Boolean = false,
    val scraperApiKey: String = "",
    val scraperApiRenderJs: Boolean = false,
    // Source URL Query String rules
    val sourceQsEnabled: Boolean = false,
    val sourceQs: String = "",
    val sourceQsExclude: String = "",
    val sourceQsLocalEnabled: Boolean = false,
    val sourceQsLocalRules: String = "",
    // Custom styles serialized as JSON array
    val customStylesJson: String = "[]"
) {
    fun activeApiKey(): String = when (provider) {
        "openai" -> openaiApiKey
        "claude" -> claudeApiKey
        "deepseek" -> deepseekApiKey
        else -> geminiApiKey
    }

    fun activeModel(): String {
        val perProvider = when (provider) {
            "openai" -> openaiModel
            "claude" -> claudeModel
            "deepseek" -> deepseekModel
            else -> geminiModel
        }
        return perProvider.ifBlank { model }
    }

    fun withModelForProvider(targetProvider: String, newModel: String): AiComposerSettings = when (targetProvider) {
        "openai" -> copy(openaiModel = newModel, model = if (provider == targetProvider) newModel else model)
        "claude" -> copy(claudeModel = newModel, model = if (provider == targetProvider) newModel else model)
        "deepseek" -> copy(deepseekModel = newModel, model = if (provider == targetProvider) newModel else model)
        else -> copy(geminiModel = newModel, model = if (provider == targetProvider) newModel else model)
    }

    fun modelForProvider(targetProvider: String): String = when (targetProvider) {
        "openai" -> openaiModel
        "claude" -> claudeModel
        "deepseek" -> deepseekModel
        else -> geminiModel
    }

    fun toBackupJson(): String {
        val customArr = try {
            JSONArray(customStylesJson.ifBlank { "[]" })
        } catch (_: Exception) {
            JSONArray()
        }
        return JSONObject()
            .put("format", "ultra_blogger_ai_backup")
            .put("version", 1)
            .put("provider", provider)
            .put("geminiApiKey", geminiApiKey)
            .put("openaiApiKey", openaiApiKey)
            .put("claudeApiKey", claudeApiKey)
            .put("deepseekApiKey", deepseekApiKey)
            .put("geminiModel", geminiModel)
            .put("openaiModel", openaiModel)
            .put("claudeModel", claudeModel)
            .put("deepseekModel", deepseekModel)
            .put("model", model)
            .put("styleSlug", styleSlug)
            .put("outputLanguage", outputLanguage)
            .put("reasoningEnabled", reasoningEnabled)
            .put("showSourceLinks", showSourceLinks)
            .put("showAiPrompt", showAiPrompt)
            .put("siteInfoEnabled", siteInfoEnabled)
            .put("siteName", siteName)
            .put("googleTranslateEnabled", googleTranslateEnabled)
            .put("localCookieEnabled", localCookieEnabled)
            .put("localCookie", localCookie)
            .put("scraperApiEnabled", scraperApiEnabled)
            .put("scraperApiKey", scraperApiKey)
            .put("scraperApiRenderJs", scraperApiRenderJs)
            .put("sourceQsEnabled", sourceQsEnabled)
            .put("sourceQs", sourceQs)
            .put("sourceQsExclude", sourceQsExclude)
            .put("sourceQsLocalEnabled", sourceQsLocalEnabled)
            .put("sourceQsLocalRules", sourceQsLocalRules)
            .put("customStyles", customArr)
            .toString(2)
    }

    companion object {
        fun fromBackupJson(rawJson: String): Result<AiComposerSettings> {
            return try {
                val obj = JSONObject(rawJson.trim())
                val format = obj.optString("format")
                if (format.isNotBlank() && format != "ultra_blogger_ai_backup") {
                    return Result.failure(IllegalArgumentException("Format file cadangan tidak dikenali."))
                }
                val customJson = obj.optJSONArray("customStyles")?.toString()
                    ?: obj.optString("customStylesJson").ifBlank { "[]" }
                val provider = obj.optString("provider", "gemini").ifBlank { "gemini" }
                val validProvider = if (provider in listOf("gemini", "openai", "claude", "deepseek")) provider else "gemini"
                Result.success(
                    AiComposerSettings(
                        provider = validProvider,
                        geminiApiKey = obj.optString("geminiApiKey"),
                        openaiApiKey = obj.optString("openaiApiKey"),
                        claudeApiKey = obj.optString("claudeApiKey"),
                        deepseekApiKey = obj.optString("deepseekApiKey"),
                        geminiModel = obj.optString("geminiModel"),
                        openaiModel = obj.optString("openaiModel"),
                        claudeModel = obj.optString("claudeModel"),
                        deepseekModel = obj.optString("deepseekModel"),
                        model = obj.optString("model"),
                        styleSlug = obj.optString("styleSlug", "journalistic").ifBlank { "journalistic" },
                        outputLanguage = obj.optString("outputLanguage"),
                        reasoningEnabled = obj.optBoolean("reasoningEnabled", true),
                        showSourceLinks = obj.optBoolean("showSourceLinks", true),
                        showAiPrompt = obj.optBoolean("showAiPrompt", true),
                        siteInfoEnabled = obj.optBoolean("siteInfoEnabled", true),
                        siteName = obj.optString("siteName"),
                        googleTranslateEnabled = obj.optBoolean("googleTranslateEnabled", false),
                        localCookieEnabled = obj.optBoolean("localCookieEnabled", false),
                        localCookie = obj.optString("localCookie"),
                        scraperApiEnabled = obj.optBoolean("scraperApiEnabled", false),
                        scraperApiKey = obj.optString("scraperApiKey"),
                        scraperApiRenderJs = obj.optBoolean("scraperApiRenderJs", false),
                        sourceQsEnabled = obj.optBoolean("sourceQsEnabled", false),
                        sourceQs = obj.optString("sourceQs"),
                        sourceQsExclude = obj.optString("sourceQsExclude"),
                        sourceQsLocalEnabled = obj.optBoolean("sourceQsLocalEnabled", false),
                        sourceQsLocalRules = obj.optString("sourceQsLocalRules"),
                        customStylesJson = customJson
                    )
                )
            } catch (e: Exception) {
                Result.failure(IllegalArgumentException("File JSON tidak valid: ${e.message ?: "gagal dibaca"}"))
            }
        }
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
        val AI_MODEL_GEMINI = stringPreferencesKey("ai_model_gemini")
        val AI_MODEL_OPENAI = stringPreferencesKey("ai_model_openai")
        val AI_MODEL_CLAUDE = stringPreferencesKey("ai_model_claude")
        val AI_MODEL_DEEPSEEK = stringPreferencesKey("ai_model_deepseek")
        val AI_STYLE_SLUG = stringPreferencesKey("ai_style_slug")
        val AI_OUTPUT_LANGUAGE = stringPreferencesKey("ai_output_language")
        val AI_REASONING_ENABLED = booleanPreferencesKey("ai_reasoning_enabled")
        val AI_SHOW_SOURCE_LINKS = booleanPreferencesKey("ai_show_source_links")
        val AI_SHOW_PROMPT = booleanPreferencesKey("ai_show_prompt")
        val AI_SITE_INFO_ENABLED = booleanPreferencesKey("ai_site_info_enabled")
        val AI_SITE_NAME = stringPreferencesKey("ai_site_name")
        val AI_GOOGLE_TRANSLATE_ENABLED = booleanPreferencesKey("ai_google_translate_enabled")
        val AI_LOCAL_COOKIE_ENABLED = booleanPreferencesKey("ai_local_cookie_enabled")
        val AI_LOCAL_COOKIE = stringPreferencesKey("ai_local_cookie")
        val AI_SCRAPERAPI_ENABLED = booleanPreferencesKey("ai_scraperapi_enabled")
        val AI_SCRAPERAPI_KEY = stringPreferencesKey("ai_scraperapi_key")
        val AI_SCRAPERAPI_RENDER_JS = booleanPreferencesKey("ai_scraperapi_render_js")
        val AI_SOURCE_QS_ENABLED = booleanPreferencesKey("ai_source_qs_enabled")
        val AI_SOURCE_QS = stringPreferencesKey("ai_source_qs")
        val AI_SOURCE_QS_EXCLUDE = stringPreferencesKey("ai_source_qs_exclude")
        val AI_SOURCE_QS_LOCAL_ENABLED = booleanPreferencesKey("ai_source_qs_local_enabled")
        val AI_SOURCE_QS_LOCAL_RULES = stringPreferencesKey("ai_source_qs_local_rules")
        val AI_CUSTOM_STYLES_JSON = stringPreferencesKey("ai_custom_styles_json")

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
            geminiModel = p[AI_MODEL_GEMINI].orEmpty(),
            openaiModel = p[AI_MODEL_OPENAI].orEmpty(),
            claudeModel = p[AI_MODEL_CLAUDE].orEmpty(),
            deepseekModel = p[AI_MODEL_DEEPSEEK].orEmpty(),
            model = p[AI_MODEL].orEmpty(),
            styleSlug = p[AI_STYLE_SLUG] ?: "journalistic",
            outputLanguage = p[AI_OUTPUT_LANGUAGE].orEmpty(),
            reasoningEnabled = p[AI_REASONING_ENABLED] ?: true,
            showSourceLinks = p[AI_SHOW_SOURCE_LINKS] ?: true,
            showAiPrompt = p[AI_SHOW_PROMPT] ?: true,
            siteInfoEnabled = p[AI_SITE_INFO_ENABLED] ?: true,
            siteName = p[AI_SITE_NAME].orEmpty(),
            googleTranslateEnabled = p[AI_GOOGLE_TRANSLATE_ENABLED] ?: false,
            localCookieEnabled = p[AI_LOCAL_COOKIE_ENABLED] ?: false,
            localCookie = p[AI_LOCAL_COOKIE].orEmpty(),
            scraperApiEnabled = p[AI_SCRAPERAPI_ENABLED] ?: false,
            scraperApiKey = p[AI_SCRAPERAPI_KEY].orEmpty(),
            scraperApiRenderJs = p[AI_SCRAPERAPI_RENDER_JS] ?: false,
            sourceQsEnabled = p[AI_SOURCE_QS_ENABLED] ?: false,
            sourceQs = p[AI_SOURCE_QS].orEmpty(),
            sourceQsExclude = p[AI_SOURCE_QS_EXCLUDE].orEmpty(),
            sourceQsLocalEnabled = p[AI_SOURCE_QS_LOCAL_ENABLED] ?: false,
            sourceQsLocalRules = p[AI_SOURCE_QS_LOCAL_RULES].orEmpty(),
            customStylesJson = p[AI_CUSTOM_STYLES_JSON].orEmpty().ifBlank { "[]" }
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
            prefs[AI_MODEL_GEMINI] = settings.geminiModel
            prefs[AI_MODEL_OPENAI] = settings.openaiModel
            prefs[AI_MODEL_CLAUDE] = settings.claudeModel
            prefs[AI_MODEL_DEEPSEEK] = settings.deepseekModel
            prefs[AI_STYLE_SLUG] = settings.styleSlug
            prefs[AI_OUTPUT_LANGUAGE] = settings.outputLanguage
            prefs[AI_REASONING_ENABLED] = settings.reasoningEnabled
            prefs[AI_SHOW_SOURCE_LINKS] = settings.showSourceLinks
            prefs[AI_SHOW_PROMPT] = settings.showAiPrompt
            prefs[AI_SITE_INFO_ENABLED] = settings.siteInfoEnabled
            prefs[AI_SITE_NAME] = settings.siteName
            prefs[AI_GOOGLE_TRANSLATE_ENABLED] = settings.googleTranslateEnabled
            prefs[AI_LOCAL_COOKIE_ENABLED] = settings.localCookieEnabled
            prefs[AI_LOCAL_COOKIE] = settings.localCookie
            prefs[AI_SCRAPERAPI_ENABLED] = settings.scraperApiEnabled
            prefs[AI_SCRAPERAPI_KEY] = settings.scraperApiKey
            prefs[AI_SCRAPERAPI_RENDER_JS] = settings.scraperApiRenderJs
            prefs[AI_SOURCE_QS_ENABLED] = settings.sourceQsEnabled
            prefs[AI_SOURCE_QS] = settings.sourceQs
            prefs[AI_SOURCE_QS_EXCLUDE] = settings.sourceQsExclude
            prefs[AI_SOURCE_QS_LOCAL_ENABLED] = settings.sourceQsLocalEnabled
            prefs[AI_SOURCE_QS_LOCAL_RULES] = settings.sourceQsLocalRules
            prefs[AI_CUSTOM_STYLES_JSON] = settings.customStylesJson.ifBlank { "[]" }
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
