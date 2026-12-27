package com.ultra.blogger.util

import android.content.Context
import android.net.Uri
import com.ultra.blogger.data.local.ImageUploadConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object ImageUploadHelper {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun uploadImage(
        context: Context,
        uri: Uri,
        config: ImageUploadConfig
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!config.isConfigured) {
                error("Atur Cloudinary atau Imgur terlebih dahulu di Menu Laci → Pengaturan Upload Gambar.")
            }

            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Gagal membaca file gambar dari galeri.")
            val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
            val ext = when {
                mimeType.contains("png") -> "png"
                mimeType.contains("webp") -> "webp"
                mimeType.contains("gif") -> "gif"
                else -> "jpg"
            }
            val fileName = "ultrablogger_${System.currentTimeMillis()}.$ext"
            val fileBody = bytes.toRequestBody(mimeType.toMediaTypeOrNull())

            if (config.provider == "IMGUR") {
                uploadToImgur(fileName, fileBody, config.imgurClientId)
            } else {
                uploadToCloudinary(fileName, fileBody, config.cloudinaryCloudName, config.cloudinaryUploadPreset)
            }
        }
    }

    private fun uploadToCloudinary(
        fileName: String,
        fileBody: okhttp3.RequestBody,
        cloudName: String,
        uploadPreset: String
    ): String {
        val url = "https://api.cloudinary.com/v1_1/${cloudName.trim()}/image/upload"
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", fileName, fileBody)
            .addFormDataPart("upload_preset", uploadPreset.trim())
            .build()

        val request = Request.Builder().url(url).post(body).build()
        return client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                error("Upload Cloudinary gagal (${response.code}): $raw")
            }
            val json = JSONObject(raw)
            json.optString("secure_url").ifBlank {
                json.optString("url").ifBlank { error("URL gambar tidak ditemukan dalam respons Cloudinary.") }
            }
        }
    }

    private fun uploadToImgur(
        fileName: String,
        fileBody: okhttp3.RequestBody,
        clientId: String
    ): String {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("image", fileName, fileBody)
            .build()

        val request = Request.Builder()
            .url("https://api.imgur.com/3/image")
            .header("Authorization", "Client-ID ${clientId.trim()}")
            .post(body)
            .build()

        return client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                error("Upload Imgur gagal (${response.code}): $raw")
            }
            val json = JSONObject(raw)
            val data = json.optJSONObject("data") ?: error("Respons Imgur tidak valid.")
            data.optString("link").ifBlank { error("URL gambar tidak ditemukan dalam respons Imgur.") }
        }
    }
}
