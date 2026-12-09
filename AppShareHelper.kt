package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

object AppShareHelper {

    fun shareInstalledApk(context: Context): Result<Unit> {
        return runCatching {
            val sourcePath = context.applicationInfo?.sourceDir
                ?.takeIf { it.isNotBlank() }
                ?: error("Installed APK path unavailable on this device.")
            val sourceFile = File(sourcePath)
            require(sourceFile.exists() && sourceFile.canRead()) {
                "Unable to read installed APK package."
            }

            val shareDir = File(context.cacheDir, "shared_apk").apply { mkdirs() }
            val targetApk = File(shareDir, "VoiceParty.apk")
            sourceFile.inputStream().use { input ->
                targetApk.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetApk
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "Voice Party APK")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Install Voice Party on Android! Tap the attached VoiceParty.apk to install and join my voice room."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Send Voice Party APK to another phone").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun shareAppDownloadLink(
        context: Context,
        publicId: String,
        downloadUrl: String
    ): Result<Unit> {
        return runCatching {
            val cleanUrl = downloadUrl.trim()
            val message = buildString {
                append("Join me on Voice Party! \uD83C\uDF99\uFE0F\uD83D\uDC51")
                if (publicId.isNotBlank()) {
                    append("\nFind my ID: $publicId")
                }
                if (cleanUrl.startsWith("https://")) {
                    append("\n\nDownload Android APK:\n$cleanUrl")
                }
            }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Join Voice Party")
                putExtra(Intent.EXTRA_TEXT, message)
            }
            val chooser = Intent.createChooser(shareIntent, "Share Voice Party Invite").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun openDownloadUrl(context: Context, downloadUrl: String): Result<Unit> {
        return runCatching {
            val cleanUrl = downloadUrl.trim()
            require(cleanUrl.startsWith("https://")) {
                "Ask Owner/Admin to set a valid https:// APK download link in Admin Center."
            }
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
        }
    }
}
