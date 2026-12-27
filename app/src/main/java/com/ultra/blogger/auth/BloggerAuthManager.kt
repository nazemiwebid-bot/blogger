package com.ultra.blogger.auth

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import java.security.MessageDigest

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
                        onError(buildDiagnosticMessage("Access token kosong dari Google."))
                    }
                }
            }
            .addOnFailureListener { exception ->
                val detail = formatException(exception)
                onError(buildDiagnosticMessage("Gagal otorisasi Google: $detail"))
            }
    }

    fun parseAuthorizationResult(intent: Intent?): Result<String> {
        if (intent == null) {
            return Result.failure(
                Exception(buildDiagnosticMessage("Otorisasi dibatalkan atau ditolak oleh Google Play Services (result=CANCELED, data=null)."))
            )
        }
        return try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(intent)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                Result.success(token)
            } else {
                Result.failure(Exception(buildDiagnosticMessage("Token OAuth kosong.")))
            }
        } catch (e: ApiException) {
            Result.failure(Exception(buildDiagnosticMessage(formatException(e))))
        } catch (e: Exception) {
            Result.failure(Exception(buildDiagnosticMessage(e.localizedMessage ?: "Error tidak diketahui.")))
        }
    }

    fun getInstalledApkSha1(): String {
        return try {
            val pm = context.packageManager
            val pkgName = context.packageName
            val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo
                val sigs = if (signingInfo?.hasMultipleSigners() == true) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo?.signingCertificateHistory
                }
                sigs?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray()
            }

            if (certBytes == null) return "Tidak terdeteksi"
            val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
            digest.joinToString(":") { "%02X".format(it) }
        } catch (e: Exception) {
            "Gagal membaca SHA-1"
        }
    }

    private fun formatException(exception: Exception): String {
        return if (exception is ApiException) {
            val statusName = CommonStatusCodes.getStatusCodeString(exception.statusCode)
            when (exception.statusCode) {
                CommonStatusCodes.DEVELOPER_ERROR ->
                    "DEVELOPER_ERROR (10): Package name atau SHA-1 APK tidak cocok dengan OAuth Client ID di Google Cloud Console."
                CommonStatusCodes.SIGN_IN_REQUIRED ->
                    "SIGN_IN_REQUIRED (4): Silakan login akun Google di perangkat."
                CommonStatusCodes.NETWORK_ERROR ->
                    "NETWORK_ERROR (7): Periksa koneksi internet."
                else -> "[$statusName / ${exception.statusCode}] ${exception.localizedMessage ?: ""}".trim()
            }
        } else {
            exception.localizedMessage ?: exception.javaClass.simpleName
        }
    }

    private fun buildDiagnosticMessage(reason: String): String {
        val sha1 = getInstalledApkSha1()
        return "$reason\n\nPaket terpasang: ${context.packageName}\nSHA-1 APK terpasang:\n$sha1"
    }

    fun clearToken(@Suppress("UNUSED_PARAMETER") accessToken: String) {
        // Token dibersihkan dari RetrofitClient & ViewModel saat logout
    }
}
