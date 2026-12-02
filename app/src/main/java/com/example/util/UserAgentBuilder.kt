package com.example.util

import android.content.Context
import android.os.Build
import android.webkit.WebSettings

object UserAgentBuilder {

  private const val APP_USER_AGENT_TOKEN = "FunSky/1.0"
  private val LINUX_ANDROID_REGEX = Regex("\\(Linux;\\s*Android[^)]*\\)")
  private val WEBVIEW_MARKER_REGEX = Regex("\\s+Version/\\d+\\.\\d+")

  fun build(context: Context): String {
    val defaultUa =
      runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull().orEmpty()
    val deviceNameModel = buildDeviceNameModel()
    val androidVersion = Build.VERSION.RELEASE.orEmpty().ifBlank { "14" }
    val buildNumber = Build.ID.orEmpty().trim()
    val deviceAndBuild =
      if (buildNumber.isNotEmpty()) {
        "$deviceNameModel Build/$buildNumber"
      } else {
        deviceNameModel
      }

    val baseUa =
      if (defaultUa.isNotBlank() && LINUX_ANDROID_REGEX.containsMatchIn(defaultUa)) {
        defaultUa
          .replace(LINUX_ANDROID_REGEX, "(Linux; Android $androidVersion; $deviceAndBuild)")
          .replace(WEBVIEW_MARKER_REGEX, "")
          .trim()
      } else {
        "Mozilla/5.0 (Linux; Android $androidVersion; $deviceAndBuild) " +
          "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
      }

    return if (baseUa.contains("FunSky", ignoreCase = true)) {
      baseUa
    } else {
      "$baseUa $APP_USER_AGENT_TOKEN"
    }
  }

  fun buildDeviceNameModel(): String {
    val manufacturer =
      Build.MANUFACTURER.orEmpty()
        .trim()
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    val model = Build.MODEL.orEmpty().trim()
    val brand =
      Build.BRAND.orEmpty()
        .trim()
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }

    val vendor = manufacturer.ifBlank { brand }
    return when {
      model.isBlank() && vendor.isBlank() -> "Android Device"
      model.isBlank() -> vendor
      vendor.isBlank() -> model
      model.startsWith(vendor, ignoreCase = true) -> model
      else -> "$vendor $model"
    }
  }
}
