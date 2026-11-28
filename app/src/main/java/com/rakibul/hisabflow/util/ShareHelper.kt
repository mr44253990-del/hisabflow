package com.rakibul.hisabflow.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Shares HisabFlow reports with other apps — fully offline, via Android
 * share intents only. Every function returns false (never throws) when no
 * app can handle the intent, so callers can show a friendly message.
 *
 * PDF files are shared through the app's FileProvider
 * (`${applicationId}.fileprovider`, cache-path in res/xml/file_paths.xml);
 * a raw file:// URI is never handed to another app.
 */
object ShareHelper {

    const val WHATSAPP_PACKAGE = "com.whatsapp"

    fun isWhatsAppInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(WHATSAPP_PACKAGE, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    /** Shares plain text (e.g. the formatted report) via the system chooser. */
    fun shareText(context: Context, text: String, title: String): Boolean {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        return launchChooser(context, intent, title)
    }

    /** Shares a PDF file via the system chooser, using a FileProvider URI. */
    fun sharePdf(context: Context, file: File, title: String): Boolean {
        val uri = contentUriFor(context, file) ?: return false
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return launchChooser(context, intent, title)
    }

    /**
     * Shares [text] and optionally [file] (a PDF) via WhatsApp when it is
     * installed. When WhatsApp is NOT installed, falls back to the generic
     * system chooser with the same content — the user can still pick any
     * other app. Returns false only when nothing can handle the intent.
     */
    fun shareViaWhatsApp(context: Context, text: String, file: File? = null): Boolean {
        if (file != null) {
            val uri = contentUriFor(context, file) ?: return false
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_TEXT, text)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                setPackage(WHATSAPP_PACKAGE)
            }
            if (isWhatsAppInstalled(context)) return launchDirect(context, intent)
            // Fallback: same PDF + text through the generic chooser.
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_TEXT, text)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            return launchChooser(context, fallback, "Share report")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            setPackage(WHATSAPP_PACKAGE)
        }
        if (isWhatsAppInstalled(context)) return launchDirect(context, intent)
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        return launchChooser(context, fallback, "Share report")
    }

    private fun contentUriFor(context: Context, file: File): Uri? {
        return runCatching {
            FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", file
            )
        }.getOrNull()
    }

    private fun launchChooser(context: Context, intent: Intent, title: String): Boolean {
        return try {
            context.startActivity(Intent.createChooser(intent, title))
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    private fun launchDirect(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }
}
