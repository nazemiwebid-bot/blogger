package com.ultra.blogger.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "blogger_studio_prefs")

data class LocalDraft(
    val title: String,
    val content: String,
    val labelsText: String,
    val isPage: Boolean,
    val editingId: String?,
    val savedAtMs: Long
)

data class ImageUploadConfig(
    val provider: String = "CLOUDINARY", // "CLOUDINARY" atau "IMGUR"
    val cloudinaryCloudName: String = "",
    val cloudinaryUploadPreset: String = "",
    val imgurClientId: String = ""
) {
    val isConfigured: Boolean
        get() = when (provider) {
            "IMGUR" -> imgurClientId.isNotBlank()
            else -> cloudinaryCloudName.isNotBlank() && cloudinaryUploadPreset.isNotBlank()
        }
}

class AppPreferences(private val context: Context) {
    companion object {
        val SELECTED_BLOG_ID = stringPreferencesKey("selected_blog_id")
        val AUTO_LOGIN_ENABLED = booleanPreferencesKey("auto_login_enabled")
        val LAST_ACCESS_TOKEN = stringPreferencesKey("last_access_token")
        val TOKEN_SAVED_AT_MS = longPreferencesKey("token_saved_at_ms")

        val DRAFT_TITLE = stringPreferencesKey("draft_title")
        val DRAFT_CONTENT = stringPreferencesKey("draft_content")
        val DRAFT_LABELS = stringPreferencesKey("draft_labels")
        val DRAFT_IS_PAGE = booleanPreferencesKey("draft_is_page")
        val DRAFT_EDITING_ID = stringPreferencesKey("draft_editing_id")
        val DRAFT_SAVED_AT_MS = longPreferencesKey("draft_saved_at_ms")

        val UPLOAD_PROVIDER = stringPreferencesKey("upload_provider")
        val CLOUDINARY_CLOUD_NAME = stringPreferencesKey("cloudinary_cloud_name")
        val CLOUDINARY_UPLOAD_PRESET = stringPreferencesKey("cloudinary_upload_preset")
        val IMGUR_CLIENT_ID = stringPreferencesKey("imgur_client_id")
    }

    val selectedBlogId: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[SELECTED_BLOG_ID]
    }

    val autoLoginEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[AUTO_LOGIN_ENABLED] ?: false
    }

    val imageUploadConfig: Flow<ImageUploadConfig> = context.dataStore.data.map { prefs ->
        ImageUploadConfig(
            provider = prefs[UPLOAD_PROVIDER] ?: "CLOUDINARY",
            cloudinaryCloudName = prefs[CLOUDINARY_CLOUD_NAME] ?: "",
            cloudinaryUploadPreset = prefs[CLOUDINARY_UPLOAD_PRESET] ?: "",
            imgurClientId = prefs[IMGUR_CLIENT_ID] ?: ""
        )
    }

    suspend fun saveSelectedBlogId(blogId: String) {
        context.dataStore.edit { prefs ->
            prefs[SELECTED_BLOG_ID] = blogId
        }
    }

    suspend fun saveSessionToken(token: String) {
        context.dataStore.edit { prefs ->
            prefs[AUTO_LOGIN_ENABLED] = true
            prefs[LAST_ACCESS_TOKEN] = token
            prefs[TOKEN_SAVED_AT_MS] = System.currentTimeMillis()
        }
    }

    suspend fun getSavedSessionToken(): Pair<String?, Long> {
        val prefs = context.dataStore.data.firstOrNull() ?: return null to 0L
        return prefs[LAST_ACCESS_TOKEN] to (prefs[TOKEN_SAVED_AT_MS] ?: 0L)
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs[AUTO_LOGIN_ENABLED] = false
            prefs.remove(LAST_ACCESS_TOKEN)
            prefs.remove(TOKEN_SAVED_AT_MS)
        }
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

    suspend fun saveImageUploadConfig(config: ImageUploadConfig) {
        context.dataStore.edit { prefs ->
            prefs[UPLOAD_PROVIDER] = config.provider
            prefs[CLOUDINARY_CLOUD_NAME] = config.cloudinaryCloudName.trim()
            prefs[CLOUDINARY_UPLOAD_PRESET] = config.cloudinaryUploadPreset.trim()
            prefs[IMGUR_CLIENT_ID] = config.imgurClientId.trim()
        }
    }
}
