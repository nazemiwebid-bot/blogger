package com.ultra.blogger.auth

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope

class BloggerAuthManager(private val context: Context) {

    companion object {
        const val BLOGGER_SCOPE = "https://www.googleapis.com/auth/blogger"
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
    }

    fun requestBloggerAuthorization(
        activity: Activity,
        onSuccess: (String) -> Unit,
        onResolutionRequired: (PendingIntent) -> Unit,
        onError: (String) -> Unit
    ) {
        val authorizationRequest = AuthorizationRequest.builder()
            .setRequestedScopes(
                listOf(
                    Scope(BLOGGER_SCOPE),
                    Scope(DRIVE_FILE_SCOPE)
                )
            )
            .build()

        Identity.getAuthorizationClient(activity)
            .authorize(authorizationRequest)
            .addOnSuccessListener { result ->
                if (result.hasResolution()) {
                    val pendingIntent = result.pendingIntent
                    if (pendingIntent != null) {
                        onResolutionRequired(pendingIntent)
                    } else {
                        onError("Tidak dapat membuka dialog persetujuan Google.")
                    }
                } else {
                    val token = result.accessToken
                    if (!token.isNullOrBlank()) {
                        onSuccess(token)
                    } else {
                        onError("Sesi Google tidak mengembalikan token akses. Silakan coba lagi.")
                    }
                }
            }
            .addOnFailureListener { exception ->
                onError(formatException(exception))
            }
    }

    fun parseAuthorizationResult(intent: Intent?): Result<String> {
        if (intent == null) {
            return Result.failure(Exception("Masuk dengan akun Google dibatalkan."))
        }
        return try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(intent)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                Result.success(token)
            } else {
                Result.failure(Exception("Token akses Google kosong. Silakan coba lagi."))
            }
        } catch (e: ApiException) {
            Result.failure(Exception(formatException(e)))
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Terjadi kesalahan saat masuk ke akun Google."))
        }
    }

    private fun formatException(exception: Exception): String {
        return if (exception is ApiException) {
            when (exception.statusCode) {
                CommonStatusCodes.SIGN_IN_REQUIRED ->
                    "Silakan pilih dan masuk dengan akun Google di perangkat ini."
                CommonStatusCodes.NETWORK_ERROR ->
                    "Tidak ada koneksi internet. Periksa jaringan Anda lalu coba lagi."
                CommonStatusCodes.CANCELED ->
                    "Masuk dengan akun Google dibatalkan."
                else -> "Gagal masuk dengan akun Google. Silakan coba beberapa saat lagi."
            }
        } else {
            exception.localizedMessage ?: "Gagal masuk dengan akun Google."
        }
    }
}
