package com.ultra.blogger.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class DriveUploadResult(
    val imageUrl: String,
    val folderId: String
)

object ImageUploadHelper {
    private const val MEDIA_FOLDER_NAME = "Ultra Blogger Media"
    private const val FOLDER_MIME_TYPE = "application/vnd.google-apps.folder"
    private const val MAX_RAW_BYTES = 10 * 1024 * 1024 // 10 MB
    private const val MAX_DIMENSION_PX = 2048
    private const val JPEG_QUALITY = 85

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun uploadToGoogleDrive(
        context: Context,
        uri: Uri,
        accessToken: String,
        cachedFolderId: String?,
        onFolderResolved: (suspend (String) -> Unit)? = null
    ): Result<DriveUploadResult> = withContext(Dispatchers.IO) {
        try {
            if (accessToken.isBlank()) {
                return@withContext Result.failure(
                    ApiStatusException(401, "Sesi Google tidak ditemukan. Silakan masuk kembali.")
                )
            }

            val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
            val isGif = mimeType.contains("gif", ignoreCase = true)
            val (bytes, finalMime, ext) = prepareImageBytes(context, uri, mimeType, isGif)
            val fileName = "ultrablogger_${System.currentTimeMillis()}.$ext"

            val validCachedId = cachedFolderId?.takeIf { it.isNotBlank() && isFolderActive(accessToken, it) }
            val folderId = validCachedId ?: findOrCreateMediaFolder(accessToken)
            if (folderId != cachedFolderId) {
                onFolderResolved?.invoke(folderId)
            }

            val fileId = try {
                uploadAndMakePublic(accessToken, folderId, fileName, finalMime, bytes)
            } catch (e: ApiStatusException) {
                // Jika folder cache baru saja dihapus permanen tepat sebelum upload, buat ulang dan coba sekali lagi.
                if (e.code == 404 && !validCachedId.isNullOrBlank()) {
                    val freshFolderId = findOrCreateMediaFolder(accessToken)
                    onFolderResolved?.invoke(freshFolderId)
                    val newFileId = uploadAndMakePublic(accessToken, freshFolderId, fileName, finalMime, bytes)
                    return@withContext Result.success(
                        DriveUploadResult(
                            imageUrl = "https://lh3.googleusercontent.com/d/$newFileId",
                            folderId = freshFolderId
                        )
                    )
                }
                throw e
            }

            Result.success(
                DriveUploadResult(
                    imageUrl = "https://lh3.googleusercontent.com/d/$fileId",
                    folderId = folderId
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun isFolderActive(accessToken: String, folderId: String): Boolean {
        val request = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$folderId?fields=id,trashed")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        return client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (response.code == 404) return false
            if (!response.isSuccessful) {
                throw mapDriveError(response.code, raw, "Gagal memverifikasi folder media di Google Drive.")
            }
            val json = JSONObject(raw)
            json.optString("id").isNotBlank() && !json.optBoolean("trashed", false)
        }
    }

    private fun uploadAndMakePublic(
        accessToken: String,
        folderId: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): String {
        val fileId = uploadFileMultipart(accessToken, folderId, fileName, mimeType, bytes)
        try {
            makeFilePublicReadable(accessToken, fileId)
        } catch (e: Exception) {
            // Hapus file privat yang gagal diberi izin publik agar tidak menjadi file yatim di Drive.
            deleteFileBestEffort(accessToken, fileId)
            throw e
        }
        return fileId
    }

    private fun deleteFileBestEffort(accessToken: String, fileId: String) {
        try {
            val request = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$fileId")
                .header("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            client.newCall(request).execute().close()
        } catch (_: Exception) {
            // Best-effort cleanup saja; error asli tetap diteruskan ke pemanggil.
        }
    }

    private fun findOrCreateMediaFolder(accessToken: String): String {
        val rawQuery = "name = '$MEDIA_FOLDER_NAME' and mimeType = '$FOLDER_MIME_TYPE' and trashed = false"
        val encodedQuery = URLEncoder.encode(rawQuery, "UTF-8")
        val searchRequest = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?q=$encodedQuery&fields=files(id,name)&pageSize=1")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        client.newCall(searchRequest).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw mapDriveError(response.code, raw, "Gagal mencari folder media di Google Drive.")
            }
            val files = JSONObject(raw).optJSONArray("files")
            if (files != null && files.length() > 0) {
                val id = files.optJSONObject(0)?.optString("id").orEmpty()
                if (id.isNotBlank()) return id
            }
        }

        val metadata = JSONObject()
            .put("name", MEDIA_FOLDER_NAME)
            .put("mimeType", FOLDER_MIME_TYPE)
            .toString()
            .toRequestBody(jsonMediaType)

        val createRequest = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?fields=id")
            .header("Authorization", "Bearer $accessToken")
            .post(metadata)
            .build()

        return client.newCall(createRequest).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw mapDriveError(response.code, raw, "Gagal membuat folder media di Google Drive.")
            }
            JSONObject(raw).optString("id").ifBlank {
                error("Google Drive tidak mengembalikan ID folder.")
            }
        }
    }

    private fun uploadFileMultipart(
        accessToken: String,
        folderId: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): String {
        val metadataJson = JSONObject()
            .put("name", fileName)
            .put("parents", JSONArray().put(folderId))
            .toString()

        val body = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(metadataJson.toRequestBody(jsonMediaType))
            .addPart(bytes.toRequestBody(mimeType.toMediaTypeOrNull()))
            .build()

        val request = Request.Builder()
            .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name")
            .header("Authorization", "Bearer $accessToken")
            .post(body)
            .build()

        return client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw mapDriveError(response.code, raw, "Gagal mengunggah gambar ke Google Drive.")
            }
            JSONObject(raw).optString("id").ifBlank {
                error("Google Drive tidak mengembalikan ID gambar.")
            }
        }
    }

    private fun makeFilePublicReadable(accessToken: String, fileId: String) {
        val permissionJson = JSONObject()
            .put("role", "reader")
            .put("type", "anyone")
            .toString()
            .toRequestBody(jsonMediaType)

        val request = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$fileId/permissions")
            .header("Authorization", "Bearer $accessToken")
            .post(permissionJson)
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw mapDriveError(response.code, raw, "Gambar terunggah, tetapi gagal mengatur akses publik.")
            }
        }
    }

    private fun mapDriveError(code: Int, rawBody: String, fallback: String): ApiStatusException {
        val apiMsg = try {
            JSONObject(rawBody).optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
        val msg = when (code) {
            401 -> "Sesi Google telah berakhir. Memperbarui autentikasi…"
            403 -> apiMsg?.let { "Akses Google Drive ditolak: $it" }
                ?: "Akses Google Drive ditolak. Pastikan Google Drive API aktif dan izin disetujui."
            else -> apiMsg ?: "$fallback (HTTP $code)"
        }
        return ApiStatusException(code, msg)
    }

    private fun prepareImageBytes(
        context: Context,
        uri: Uri,
        mimeType: String,
        isGif: Boolean
    ): Triple<ByteArray, String, String> {
        if (isGif) {
            val raw = readBytesWithLimit(context, uri, MAX_RAW_BYTES)
            return Triple(raw, "image/gif", "gif")
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val opened = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
            true
        } ?: false
        if (!opened) {
            error("Gagal membaca file gambar dari galeri.")
        }

        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            val fallback = readBytesWithLimit(context, uri, MAX_RAW_BYTES)
            return Triple(fallback, mimeType, extensionFromMime(mimeType))
        }

        var sampleSize = 1
        while (maxSide / sampleSize > MAX_DIMENSION_PX) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Gagal memproses file gambar.")

        return try {
            val out = ByteArrayOutputStream()
            val isPng = mimeType.contains("png", ignoreCase = true)
            if (isPng) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                val compressed = out.toByteArray()
                if (compressed.size <= MAX_RAW_BYTES) {
                    Triple(compressed, "image/png", "png")
                } else {
                    out.reset()
                    bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                    Triple(out.toByteArray(), "image/jpeg", "jpg")
                }
            } else {
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                Triple(out.toByteArray(), "image/jpeg", "jpg")
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun readBytesWithLimit(context: Context, uri: Uri, maxBytes: Int): ByteArray {
        return context.contentResolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    error("Ukuran gambar terlalu besar (maksimal ${maxBytes / (1024 * 1024)} MB).")
                }
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        } ?: error("Gagal membaca file gambar dari galeri.")
    }

    private fun extensionFromMime(mimeType: String): String = when {
        mimeType.contains("png", ignoreCase = true) -> "png"
        mimeType.contains("webp", ignoreCase = true) -> "webp"
        mimeType.contains("gif", ignoreCase = true) -> "gif"
        else -> "jpg"
    }
}
