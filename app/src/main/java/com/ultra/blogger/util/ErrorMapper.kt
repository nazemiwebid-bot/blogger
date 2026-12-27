package com.ultra.blogger.util

import org.json.JSONObject
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ApiStatusException(
    val code: Int,
    override val message: String
) : Exception(message)

object ErrorMapper {
    fun isUnauthorized(error: Throwable?): Boolean {
        return (error as? HttpException)?.code() == 401 ||
            (error as? ApiStatusException)?.code == 401
    }

    fun toUserMessage(error: Throwable?, fallback: String): String {
        if (error == null) return fallback
        return when (error) {
            is ApiStatusException -> error.message.ifBlank { "$fallback (HTTP ${error.code})" }
            is HttpException -> formatHttpError(error, fallback)
            is UnknownHostException -> "Tidak ada koneksi internet. Periksa jaringan Anda lalu coba lagi."
            is SocketTimeoutException -> "Koneksi ke server habis waktu. Coba beberapa saat lagi."
            is IOException -> "Gangguan jaringan terjadi. Periksa koneksi internet Anda."
            else -> error.localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
        }
    }

    private fun formatHttpError(exception: HttpException, fallback: String): String {
        val code = exception.code()
        val apiMessage = extractGoogleApiMessage(exception)
        return when (code) {
            400 -> apiMessage?.let { "Permintaan tidak valid: $it" } ?: "Data yang dikirim tidak valid (HTTP 400)."
            401 -> "Sesi Google telah berakhir. Memperbarui autentikasi…"
            403 -> apiMessage?.let { "Akses ditolak: $it" }
                ?: "Anda tidak memiliki izin untuk aksi ini atau kuota API habis (HTTP 403)."
            404 -> "Data atau blog tidak ditemukan di Blogger (HTTP 404)."
            429 -> "Terlalu banyak permintaan dalam waktu singkat. Tunggu sebentar lalu coba lagi (HTTP 429)."
            in 500..599 -> "Server Blogger sedang mengalami gangguan (HTTP $code). Coba lagi nanti."
            else -> apiMessage?.ifBlank { null } ?: "$fallback (HTTP $code)"
        }
    }

    private fun extractGoogleApiMessage(exception: HttpException): String? {
        return try {
            val raw = exception.response()?.errorBody()?.string()?.takeIf { it.isNotBlank() } ?: return null
            val json = JSONObject(raw)
            json.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }
}
