package com.jhaiian.clint.mediacapture

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import com.jhaiian.clint.R
import java.util.Locale

/**
 * Hands a captured media link to an external download manager such as 1DM or ADM.
 * If none of the known managers is installed, Android's own app chooser is shown so the
 * user can pick any app that can download the link.
 */
object ExternalDownloader {
    private val KNOWN_PACKAGES = listOf(
        "idm.internet.download.manager.plus", // 1DM+
        "idm.internet.download.manager", // 1DM
        "idm.internet.download.manager.adm.lite", // 1DM Lite
        "com.dv.adm.pay", // ADM Pro
        "com.dv.adm" // ADM
    )

    private const val EXTRA_BROWSER_HEADERS = "com.android.browser.headers"

    fun installedPackage(context: Context): String? =
        KNOWN_PACKAGES.firstOrNull { pkg ->
            runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess
        }

    fun send(context: Context, media: DetectedMedia, title: String?) {
        val format = media.format.uppercase(Locale.ROOT)
        val url = if (format == "DASH") media.groupUrl ?: media.url else media.url
        val headers = Bundle().apply {
            if (media.pageUrl.isNotBlank()) putString("Referer", media.pageUrl)
            media.requestHeaders.forEach { (key, value) ->
                if (key.equals("Range", true) || key.equals("Host", true)) return@forEach
                if (key.isNotBlank() && value.isNotBlank()) putString(key, value)
            }
        }
        val base = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(url), "video/*")
            putExtra(EXTRA_BROWSER_HEADERS, headers)
            title?.takeIf { it.isNotBlank() }?.let { putExtra(Intent.EXTRA_TITLE, it) }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val target = installedPackage(context)
        val intent = if (target != null) {
            Intent(base).setPackage(target)
        } else {
            Intent.createChooser(base, context.getString(R.string.media_capture_external_chooser))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.media_capture_external_missing, Toast.LENGTH_LONG).show()
        }
    }
}
