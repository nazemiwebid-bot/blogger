package com.ultra.blogger.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object IntentHelper {
    fun openExternalUrl(context: Context, rawUrl: String?): Boolean {
        val safeUrl = rawUrl?.let { HtmlFormatter.sanitizeUrl(it) } ?: run {
            Toast.makeText(context, "Tautan tidak valid.", Toast.LENGTH_SHORT).show()
            return false
        }
        val uri = Uri.parse(safeUrl)
        if (uri.scheme != "http" && uri.scheme != "https") {
            Toast.makeText(context, "Hanya tautan http/https yang dapat dibuka.", Toast.LENGTH_SHORT).show()
            return false
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Tidak ada aplikasi browser untuk membuka tautan ini.", Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun shareTextLink(context: Context, title: String, url: String) {
        val safeUrl = HtmlFormatter.sanitizeUrl(url) ?: run {
            Toast.makeText(context, "Tautan tidak valid untuk dibagikan.", Toast.LENGTH_SHORT).show()
            return
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "$title\n$safeUrl")
        }
        try {
            context.startActivity(Intent.createChooser(sendIntent, "Bagikan tautan"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Tidak ada aplikasi untuk membagikan tautan.", Toast.LENGTH_SHORT).show()
        }
    }
}
