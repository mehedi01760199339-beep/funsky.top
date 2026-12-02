package com.example.webview

import android.webkit.CookieManager
import android.webkit.ServiceWorkerClient
import android.webkit.ServiceWorkerController
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

object ServiceWorkerUaHelper {

  fun configure(userAgent: String) {
    runCatching {
      val controller = ServiceWorkerController.getInstance()
      controller.serviceWorkerWebSettings.apply {
        allowContentAccess = true
        allowFileAccess = true
        cacheMode = WebSettings.LOAD_DEFAULT
      }
      controller.setServiceWorkerClient(
        object : ServiceWorkerClient() {
          override fun shouldInterceptRequest(request: WebResourceRequest): WebResourceResponse? {
            val url = request.url ?: return null
            val scheme = url.scheme?.lowercase().orEmpty()
            val host = url.host?.lowercase().orEmpty()
            if ((scheme != "http" && scheme != "https") || !host.endsWith("funsky.top")) {
              return null
            }
            if (!request.method.equals("GET", ignoreCase = true)) {
              return null
            }
            if (request.requestHeaders?.keys?.any { it.equals("Range", ignoreCase = true) } == true) {
              return null
            }
            return fetchWithCustomUserAgent(url.toString(), request.requestHeaders, userAgent)
          }
        }
      )
    }
  }

  private fun fetchWithCustomUserAgent(
    urlString: String,
    requestHeaders: Map<String, String>?,
    userAgent: String,
  ): WebResourceResponse? {
    return try {
      val conn =
        (URL(urlString).openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          instanceFollowRedirects = true
          connectTimeout = 15_000
          readTimeout = 20_000
          useCaches = true
          requestHeaders?.forEach { (key, value) ->
            if (!key.equals("User-Agent", ignoreCase = true) &&
              !key.equals("Accept-Encoding", ignoreCase = true) &&
              !key.equals("Host", ignoreCase = true)
            ) {
              setRequestProperty(key, value)
            }
          }
          setRequestProperty("User-Agent", userAgent)
          val cookies = runCatching { CookieManager.getInstance().getCookie(urlString) }.getOrNull()
          if (!cookies.isNullOrBlank()) {
            setRequestProperty("Cookie", cookies)
          }
        }

      val statusCode = conn.responseCode
      if (statusCode == HttpURLConnection.HTTP_NOT_MODIFIED ||
        statusCode == HttpURLConnection.HTTP_NO_CONTENT ||
        statusCode < 200
      ) {
        conn.disconnect()
        return null
      }

      val cookieManager = CookieManager.getInstance()
      conn.headerFields.forEach { (key, values) ->
        if (key != null && key.equals("Set-Cookie", ignoreCase = true)) {
          values.forEach { cookie ->
            if (!cookie.isNullOrBlank()) {
              cookieManager.setCookie(urlString, cookie)
            }
          }
        }
      }

      val rawContentType = conn.contentType.orEmpty()
      val mimeType = rawContentType.substringBefore(';').trim().ifEmpty { "text/html" }
      val charset =
        rawContentType
          .split(';')
          .map { it.trim() }
          .firstOrNull { it.startsWith("charset=", ignoreCase = true) }
          ?.substringAfter('=')
          ?.trim()
          ?.takeIf { it.isNotEmpty() }
          ?: "UTF-8"

      val responseHeaders = mutableMapOf<String, String>()
      conn.headerFields.forEach { (key, values) ->
        if (key != null &&
          !key.equals("Content-Encoding", ignoreCase = true) &&
          !key.equals("Transfer-Encoding", ignoreCase = true) &&
          !key.equals("Content-Length", ignoreCase = true)
        ) {
          val joined = values.filterNotNull().joinToString(", ")
          if (joined.isNotEmpty()) {
            responseHeaders[key] = joined
          }
        }
      }

      val rawStream =
        if (statusCode in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
      val finalStream =
        if (conn.contentEncoding.equals("gzip", ignoreCase = true)) {
          GZIPInputStream(rawStream)
        } else {
          rawStream
        }

      val reasonPhrase = conn.responseMessage?.takeIf { it.isNotBlank() } ?: "OK"
      WebResourceResponse(mimeType, charset, statusCode, reasonPhrase, responseHeaders, finalStream)
    } catch (_: Exception) {
      null
    }
  }
}
