package com.ultra.blogger.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.ultra.blogger.util.AiImagePlanResult
import com.ultra.blogger.util.AiImagePlacement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class SavedAiImagePlan(
    val plan: AiImagePlanResult,
    val attachedUrls: Map<String, String>
)

data class AiHistoryEntry(
    val id: Long,
    val postKey: String,
    val toolType: String,
    val actionLabel: String,
    val title: String,
    val content: String,
    val createdAt: Long
)

/**
 * Database lokal SQLite untuk Ultra Blogger (setara fungsi wp_posts/wp_postmeta
 * pada WordPress tanpa memerlukan server MySQL atau plugin KSP tambahan).
 *
 * Tabel:
 * - ai_image_plans: menyimpan hasil AI Gambar & URL gambar terpasang per postingan.
 * - ai_history: riwayat hasil AI Penulis, AI Editor, dan AI Gambar (maks. 100 entri terbaru).
 */
class UltraBloggerDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_IMAGE_PLANS (
                post_key TEXT PRIMARY KEY,
                featured_alt TEXT NOT NULL DEFAULT '',
                featured_caption TEXT NOT NULL DEFAULT '',
                featured_prompt TEXT NOT NULL DEFAULT '',
                featured_url TEXT NOT NULL DEFAULT '',
                placements_json TEXT NOT NULL DEFAULT '[]',
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_AI_HISTORY (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                post_key TEXT NOT NULL,
                tool_type TEXT NOT NULL,
                action_label TEXT NOT NULL,
                title TEXT NOT NULL DEFAULT '',
                content TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_ai_history_created ON $TABLE_AI_HISTORY (created_at DESC)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    suspend fun saveImagePlan(
        postKey: String,
        plan: AiImagePlanResult,
        attachedUrls: Map<String, String>
    ) = withContext(Dispatchers.IO) {
        val cleanKey = postKey.trim().ifBlank { "new_post" }
        val placementsArr = JSONArray()
        plan.placements.forEachIndexed { idx, p ->
            placementsArr.put(
                JSONObject()
                    .put("h2_heading", p.h2Heading)
                    .put("h2_index", p.h2Index)
                    .put("alt_text", p.altText)
                    .put("caption", p.caption)
                    .put("image_prompt", p.imagePrompt)
                    .put("image_url", attachedUrls["h2_$idx"].orEmpty())
            )
        }
        val values = ContentValues().apply {
            put("post_key", cleanKey)
            put("featured_alt", plan.featuredAlt)
            put("featured_caption", plan.featuredCaption)
            put("featured_prompt", plan.featuredPrompt)
            put("featured_url", attachedUrls["featured"].orEmpty())
            put("placements_json", placementsArr.toString())
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict(
            TABLE_IMAGE_PLANS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    suspend fun loadImagePlan(postKey: String): SavedAiImagePlan? = withContext(Dispatchers.IO) {
        val cleanKey = postKey.trim().ifBlank { "new_post" }
        readableDatabase.rawQuery(
            """
            SELECT featured_alt, featured_caption, featured_prompt, featured_url, placements_json
            FROM $TABLE_IMAGE_PLANS
            WHERE post_key = ?
            LIMIT 1
            """.trimIndent(),
            arrayOf(cleanKey)
        ).use { cursor ->
            if (!cursor.moveToFirst()) return@withContext null
            val featAlt = cursor.getString(0).orEmpty()
            val featCaption = cursor.getString(1).orEmpty()
            val featPrompt = cursor.getString(2).orEmpty()
            val featUrl = cursor.getString(3).orEmpty()
            val placementsJson = cursor.getString(4).orEmpty()

            val attached = mutableMapOf<String, String>()
            if (featUrl.isNotBlank()) attached["featured"] = featUrl

            val placements = buildList {
                val arr = try {
                    JSONArray(placementsJson)
                } catch (_: Exception) {
                    null
                }
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val url = obj.optString("image_url").trim()
                        if (url.isNotEmpty()) attached["h2_$i"] = url
                        add(
                            AiImagePlacement(
                                h2Heading = obj.optString("h2_heading").trim(),
                                h2Index = obj.optInt("h2_index", i + 1),
                                altText = obj.optString("alt_text").trim(),
                                caption = obj.optString("caption").trim(),
                                imagePrompt = obj.optString("image_prompt").trim()
                            )
                        )
                    }
                }
            }

            SavedAiImagePlan(
                plan = AiImagePlanResult(
                    featuredAlt = featAlt,
                    featuredCaption = featCaption,
                    featuredPrompt = featPrompt,
                    placements = placements
                ),
                attachedUrls = attached
            )
        }
    }

    suspend fun moveImagePlan(fromKey: String, toKey: String) = withContext(Dispatchers.IO) {
        val cleanFrom = fromKey.trim()
        val cleanTo = toKey.trim()
        if (cleanFrom.isEmpty() || cleanTo.isEmpty() || cleanFrom == cleanTo) return@withContext
        val saved = loadImagePlan(cleanFrom) ?: return@withContext
        saveImagePlan(cleanTo, saved.plan, saved.attachedUrls)
        deleteImagePlan(cleanFrom)
    }

    suspend fun deleteImagePlan(postKey: String) = withContext(Dispatchers.IO) {
        val cleanKey = postKey.trim().ifBlank { "new_post" }
        writableDatabase.delete(TABLE_IMAGE_PLANS, "post_key = ?", arrayOf(cleanKey))
    }

    suspend fun addAiHistory(
        postKey: String,
        toolType: String,
        actionLabel: String,
        title: String,
        content: String
    ) = withContext(Dispatchers.IO) {
        if (content.isBlank()) return@withContext
        val db = writableDatabase
        val values = ContentValues().apply {
            put("post_key", postKey.trim().ifBlank { "new_post" })
            put("tool_type", toolType)
            put("action_label", actionLabel)
            put("title", title.trim())
            put("content", content)
            put("created_at", System.currentTimeMillis())
        }
        db.insert(TABLE_AI_HISTORY, null, values)
        // Jaga ukuran database tetap ringan: simpan maks. 100 entri terbaru
        db.execSQL(
            """
            DELETE FROM $TABLE_AI_HISTORY
            WHERE id NOT IN (
                SELECT id FROM $TABLE_AI_HISTORY
                ORDER BY created_at DESC, id DESC
                LIMIT $MAX_HISTORY_ROWS
            )
            """.trimIndent()
        )
    }

    suspend fun getRecentAiHistory(limit: Int = 20): List<AiHistoryEntry> = withContext(Dispatchers.IO) {
        val safeLimit = limit.coerceIn(1, MAX_HISTORY_ROWS)
        buildList {
            readableDatabase.rawQuery(
                """
                SELECT id, post_key, tool_type, action_label, title, content, created_at
                FROM $TABLE_AI_HISTORY
                ORDER BY created_at DESC, id DESC
                LIMIT ?
                """.trimIndent(),
                arrayOf(safeLimit.toString())
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    add(
                        AiHistoryEntry(
                            id = cursor.getLong(0),
                            postKey = cursor.getString(1).orEmpty(),
                            toolType = cursor.getString(2).orEmpty(),
                            actionLabel = cursor.getString(3).orEmpty(),
                            title = cursor.getString(4).orEmpty(),
                            content = cursor.getString(5).orEmpty(),
                            createdAt = cursor.getLong(6)
                        )
                    )
                }
            }
        }
    }

    companion object {
        private const val DB_NAME = "ultra_blogger.db"
        private const val DB_VERSION = 1
        private const val TABLE_IMAGE_PLANS = "ai_image_plans"
        private const val TABLE_AI_HISTORY = "ai_history"
        private const val MAX_HISTORY_ROWS = 100

        @Volatile
        private var instance: UltraBloggerDatabase? = null

        fun getInstance(context: Context): UltraBloggerDatabase {
            return instance ?: synchronized(this) {
                instance ?: UltraBloggerDatabase(context).also { instance = it }
            }
        }
    }
}
