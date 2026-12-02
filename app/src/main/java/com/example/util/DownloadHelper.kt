package com.example.util

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import com.example.R
import java.io.File
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object DownloadHelper {

  private const val SUBFOLDER = "FunSky"

  private val RFC5987_FILENAME_REGEX =
    Regex("""filename\*\s*=\s*(?:UTF-8|utf-8)?''([^;]+)""", RegexOption.IGNORE_CASE)
  private val QUOTED_FILENAME_REGEX =
    Regex("""filename\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
  private val UNQUOTED_FILENAME_REGEX =
    Regex("""filename\s*=\s*([^;\s]+)""", RegexOption.IGNORE_CASE)

  data class DownloadResult(val success: Boolean, val fileName: String, val message: String)

  fun resolveFileName(
    url: String,
    contentDisposition: String?,
    mimeType: String?,
    preferredName: String? = null,
  ): String {
    val fromPreferred = preferredName?.trim()?.takeIf { it.isNotEmpty() }
    val fromDisposition = extractFileNameFromDisposition(contentDisposition)
    val guessed =
      if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
        URLUtil.guessFileName(url, contentDisposition, mimeType)
      } else {
        null
      }

    var rawName = fromPreferred ?: fromDisposition ?: guessed ?: "funsky_download_${System.currentTimeMillis()}"
    rawName = sanitizeFileName(rawName)

    if (!rawName.contains('.') && !mimeType.isNullOrBlank()) {
      val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType.substringBefore(';').trim())
      if (!ext.isNullOrBlank()) {
        rawName = "$rawName.$ext"
      }
    }
    return rawName
  }

  fun enqueueHttpDownload(
    context: Context,
    url: String,
    userAgent: String,
    contentDisposition: String?,
    mimeType: String?,
  ): DownloadResult {
    val fileName = resolveFileName(url, contentDisposition, mimeType)
    return try {
      ensureLegacySubfolderExists()
      val request =
        DownloadManager.Request(Uri.parse(url)).apply {
          if (!mimeType.isNullOrBlank()) {
            setMimeType(mimeType.substringBefore(';').trim())
          }
          val cookies = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
          if (!cookies.isNullOrBlank()) {
            addRequestHeader("Cookie", cookies)
          }
          if (userAgent.isNotBlank()) {
            addRequestHeader("User-Agent", userAgent)
          }
          setTitle(fileName)
          setDescription(context.getString(R.string.download_started, fileName))
          setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
          setAllowedOverMetered(true)
          setAllowedOverRoaming(true)
          setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "$SUBFOLDER/$fileName")
        }

      val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
      manager.enqueue(request)
      DownloadResult(
        success = true,
        fileName = fileName,
        message = context.getString(R.string.download_started, fileName),
      )
    } catch (_: Exception) {
      DownloadResult(
        success = false,
        fileName = fileName,
        message = context.getString(R.string.download_failed, fileName),
      )
    }
  }

  fun saveDataUriToFunSkyDownloads(
    context: Context,
    dataUri: String,
    suggestedName: String?,
    fallbackMimeType: String?,
  ): DownloadResult {
    val commaIdx = dataUri.indexOf(',')
    if (!dataUri.startsWith("data:", ignoreCase = true) || commaIdx <= 5) {
      val fallback = sanitizeFileName(suggestedName ?: "file_${System.currentTimeMillis()}")
      return DownloadResult(false, fallback, context.getString(R.string.download_failed, fallback))
    }

    val header = dataUri.substring(5, commaIdx)
    val payload = dataUri.substring(commaIdx + 1)
    val isBase64 = header.endsWith(";base64", ignoreCase = true)
    val parsedMime =
      header.substringBefore(';').trim().ifEmpty { fallbackMimeType?.substringBefore(';')?.trim().orEmpty() }
    val resolvedMime = parsedMime.ifEmpty { "application/octet-stream" }
    val fileName = resolveFileName("data://local", null, resolvedMime, suggestedName)

    val bytes =
      try {
        if (isBase64) {
          Base64.decode(payload, Base64.DEFAULT)
        } else {
          URLDecoder.decode(payload, StandardCharsets.UTF_8.name()).toByteArray(StandardCharsets.UTF_8)
        }
      } catch (_: Exception) {
        return DownloadResult(false, fileName, context.getString(R.string.download_failed, fileName))
      }

    return writeBytesToFunSkyDownloads(context, bytes, fileName, resolvedMime)
  }

  private fun writeBytesToFunSkyDownloads(
    context: Context,
    bytes: ByteArray,
    fileName: String,
    mimeType: String,
  ): DownloadResult {
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val resolver = context.contentResolver
        val values =
          ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$SUBFOLDER")
            put(MediaStore.Downloads.IS_PENDING, 1)
          }
        val uri =
          resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return DownloadResult(false, fileName, context.getString(R.string.download_failed, fileName))

        resolver.openOutputStream(uri)?.use { out -> out.write(bytes) }
          ?: return DownloadResult(false, fileName, context.getString(R.string.download_failed, fileName))

        val doneValues = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
        resolver.update(uri, doneValues, null, null)
      } else {
        @Suppress("DEPRECATION")
        val downloadsDir =
          File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), SUBFOLDER)
        if (!downloadsDir.exists()) {
          downloadsDir.mkdirs()
        }
        val outFile = uniqueFile(downloadsDir, fileName)
        outFile.outputStream().use { it.write(bytes) }
        MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf(mimeType), null)
      }

      DownloadResult(
        success = true,
        fileName = fileName,
        message = context.getString(R.string.download_completed, fileName),
      )
    } catch (_: Exception) {
      DownloadResult(false, fileName, context.getString(R.string.download_failed, fileName))
    }
  }

  private fun ensureLegacySubfolderExists() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
      @Suppress("DEPRECATION")
      val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), SUBFOLDER)
      if (!dir.exists()) {
        runCatching { dir.mkdirs() }
      }
    }
  }

  private fun extractFileNameFromDisposition(disposition: String?): String? {
    if (disposition.isNullOrBlank()) return null

    RFC5987_FILENAME_REGEX.find(disposition)?.groupValues?.getOrNull(1)?.let { encoded ->
      return runCatching { URLDecoder.decode(encoded.trim(), StandardCharsets.UTF_8.name()) }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
    }

    QUOTED_FILENAME_REGEX.find(disposition)?.groupValues?.getOrNull(1)?.let { quoted ->
      return runCatching { URLDecoder.decode(quoted.trim(), StandardCharsets.UTF_8.name()) }
        .getOrElse { quoted.trim() }
        .takeIf { it.isNotBlank() }
    }

    UNQUOTED_FILENAME_REGEX.find(disposition)?.groupValues?.getOrNull(1)?.let { raw ->
      return runCatching { URLDecoder.decode(raw.trim(), StandardCharsets.UTF_8.name()) }
        .getOrElse { raw.trim() }
        .takeIf { it.isNotBlank() }
    }

    return null
  }

  private fun sanitizeFileName(name: String): String {
    val cleaned =
      name
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .replace(Regex("""[:*?"<>|]"""), "_")
        .trim()
    return cleaned.ifBlank { "funsky_file_${System.currentTimeMillis()}" }
  }

  private fun uniqueFile(dir: File, fileName: String): File {
    var candidate = File(dir, fileName)
    if (!candidate.exists()) return candidate
    val dotIdx = fileName.lastIndexOf('.')
    val base = if (dotIdx > 0) fileName.substring(0, dotIdx) else fileName
    val ext = if (dotIdx > 0) fileName.substring(dotIdx) else ""
    var count = 1
    while (candidate.exists()) {
      candidate = File(dir, "${base}_($count)$ext")
      count++
    }
    return candidate
  }
}
