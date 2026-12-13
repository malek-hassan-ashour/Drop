package com.junkfood.seal.util

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.junkfood.seal.R

object DropLinks {
    const val OFFICIAL_WEBSITE_URL = "https://drop-website-one.vercel.app/"
    const val GITHUB_OWNER = "malekhassan384-ship-it"
    const val GITHUB_REPO = "Drop-Downloader-"
    const val DEVELOPER_GITHUB = "https://github.com/malekhassan384-ship-it"
    const val REPOSITORY_URL = "https://github.com/malekhassan384-ship-it/Drop-Downloader-"
    const val RELEASES_URL = "https://github.com/malekhassan384-ship-it/Drop-Downloader-/releases"
    const val LATEST_RELEASE_URL =
        "https://github.com/malekhassan384-ship-it/Drop-Downloader-/releases/latest"
    const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/malekhassan384-ship-it/Drop-Downloader-/releases/latest"
    const val RELEASES_API_URL =
        "https://api.github.com/repos/malekhassan384-ship-it/Drop-Downloader-/releases"
    const val ISSUES_URL = "https://github.com/malekhassan384-ship-it/Drop-Downloader-/issues"
    const val TELEGRAM_URL = "https://t.me/Sphin_88"
    const val SUPPORT_EMAIL = "malekhassan384@gmail.com"
    const val YTDLP_REPO_URL = "https://github.com/yt-dlp/yt-dlp"
    const val YTDLP_ISSUES_URL = "https://github.com/yt-dlp/yt-dlp/issues/3766"
}

object SafeIntentUtil {
    fun normalizeExternalUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase()
        return if (lower.startsWith("https://") || lower.startsWith("http://")) {
            trimmed
        } else {
            null
        }
    }

    fun buildMailtoUriString(
        email: String = DropLinks.SUPPORT_EMAIL,
        subject: String = "",
        body: String = "",
    ): String {
        val cleanEmail = email.trim()
        val params = buildList {
            if (subject.isNotBlank()) {
                val encodedSubject =
                    java.net.URLEncoder.encode(subject, "UTF-8").replace("+", "%20")
                add("subject=$encodedSubject")
            }
            if (body.isNotBlank()) {
                val encodedBody =
                    java.net.URLEncoder.encode(body, "UTF-8").replace("+", "%20")
                add("body=$encodedBody")
            }
        }
        return if (params.isEmpty()) {
            "mailto:$cleanEmail"
        } else {
            "mailto:$cleanEmail?${params.joinToString("&")}"
        }
    }

    fun openExternalUrl(context: Context, rawUrl: String): Boolean {
        val normalized = normalizeExternalUrl(rawUrl) ?: return false
        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            copyToClipboardAndToast(
                context = context,
                label = "DROP Link",
                value = normalized,
                message = context.getString(R.string.drop_about_no_browser),
            )
            false
        } catch (_: SecurityException) {
            copyToClipboardAndToast(
                context = context,
                label = "DROP Link",
                value = normalized,
                message = context.getString(R.string.drop_about_link_copied),
            )
            false
        }
    }

    fun openSupportEmail(
        context: Context,
        email: String = DropLinks.SUPPORT_EMAIL,
        subject: String = context.getString(R.string.drop_about_support_subject),
        body: String = "",
    ): Boolean {
        val uri = Uri.parse(buildMailtoUriString(email = email, subject = subject, body = body))
        val intent =
            Intent(Intent.ACTION_SENDTO, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            copyToClipboardAndToast(
                context = context,
                label = "Support Email",
                value = email,
                message = context.getString(R.string.drop_about_no_email_app, email),
            )
            false
        } catch (_: SecurityException) {
            copyToClipboardAndToast(
                context = context,
                label = "Support Email",
                value = email,
                message = context.getString(R.string.drop_about_email_copied, email),
            )
            false
        }
    }

    private fun copyToClipboardAndToast(
        context: Context,
        label: String,
        value: String,
        message: String,
    ) {
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
        }
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
}
