package com.example.bloggerstudio.auth

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope

class BloggerAuthManager(private val context: Context) {

    companion object {
        const val BLOGGER_SCOPE = "https://www.googleapis.com/auth/blogger"
    }

    fun requestBloggerAuthorization(
        activity: Activity,
        onSuccess: (String) -> Unit,
        onResolutionRequired: (PendingIntent) -> Unit,
        onError: (String) -> Unit
    ) {
        val authorizationRequest = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(BLOGGER_SCOPE)))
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
                        onError("Access token kosong. Pastikan OAuth Client Android & SHA-1 sudah benar.")
                    }
                }
            }
            .addOnFailureListener { exception ->
                onError(
                    "Gagal otorisasi Google: ${exception.localizedMessage ?: "Periksa konfigurasi SHA-1 & OAuth Client di Google Cloud Console."}"
                )
            }
    }

    fun getAccessTokenFromIntent(intent: Intent): String? {
        return try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(intent)
            result.accessToken
        } catch (e: ApiException) {
            null
        }
    }

    fun clearToken(accessToken: String) {
        val request = ClearTokenRequest.builder()
            .setToken(accessToken)
            .build()
        Identity.getAuthorizationClient(context).clearToken(request)
    }
}
