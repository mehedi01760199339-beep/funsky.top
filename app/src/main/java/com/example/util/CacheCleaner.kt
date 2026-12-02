package com.example.util

import android.content.Context
import android.webkit.WebView
import java.io.File

object CacheCleaner {

  const val CACHE_CLEAN_INTERVAL_MS = 6L * 60L * 60L * 1000L // 6 hours
  private const val PREFS_NAME = "funsky_cache_prefs"
  private const val KEY_LAST_CLEAN_MS = "last_cache_clean_time_ms"

  fun cleanIfIntervalElapsed(
    context: Context,
    webView: WebView?,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean {
    val appContext = context.applicationContext
    val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val lastCleanMs = prefs.getLong(KEY_LAST_CLEAN_MS, 0L)

    if (lastCleanMs == 0L) {
      prefs.edit().putLong(KEY_LAST_CLEAN_MS, nowMs).apply()
      return false
    }

    if (nowMs - lastCleanMs >= CACHE_CLEAN_INTERVAL_MS) {
      cleanNow(appContext, webView, nowMs)
      return true
    }
    return false
  }

  fun remainingMillisUntilNextClean(
    context: Context,
    nowMs: Long = System.currentTimeMillis(),
  ): Long {
    val appContext = context.applicationContext
    val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val lastCleanMs = prefs.getLong(KEY_LAST_CLEAN_MS, 0L)
    if (lastCleanMs == 0L) {
      prefs.edit().putLong(KEY_LAST_CLEAN_MS, nowMs).apply()
      return CACHE_CLEAN_INTERVAL_MS
    }
    val elapsed = (nowMs - lastCleanMs).coerceAtLeast(0L)
    return (CACHE_CLEAN_INTERVAL_MS - elapsed).coerceAtLeast(0L)
  }

  fun cleanNow(
    context: Context,
    webView: WebView?,
    nowMs: Long = System.currentTimeMillis(),
  ) {
    val appContext = context.applicationContext
    runCatching {
      webView?.clearCache(true)
    }
    runCatching {
      deleteChildren(appContext.cacheDir)
    }
    runCatching {
      deleteChildren(appContext.codeCacheDir)
    }
    appContext
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putLong(KEY_LAST_CLEAN_MS, nowMs)
      .apply()
  }

  private fun deleteChildren(dir: File?) {
    if (dir == null || !dir.exists()) return
    dir.listFiles()?.forEach { child ->
      runCatching { child.deleteRecursively() }
    }
  }
}
