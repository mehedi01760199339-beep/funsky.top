package com.example

import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ui.FunSkyWebViewScreen
import com.example.ui.theme.FunSkyTheme
import com.example.util.CacheCleaner
import com.example.util.NetworkMonitor

class MainActivity : ComponentActivity() {

  private lateinit var networkMonitor: NetworkMonitor
  private var activeWebView: WebView? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    networkMonitor = NetworkMonitor(applicationContext)
    networkMonitor.start()

    setContent {
      FunSkyTheme {
        FunSkyWebViewScreen(
          networkMonitor = networkMonitor,
          onWebViewReady = { webView ->
            activeWebView = webView
            CacheCleaner.cleanIfIntervalElapsed(applicationContext, webView)
          },
        )
      }
    }
  }

  override fun onResume() {
    super.onResume()
    activeWebView?.let { webView ->
      webView.onResume()
      CacheCleaner.cleanIfIntervalElapsed(applicationContext, webView)
    }
  }

  override fun onPause() {
    activeWebView?.onPause()
    super.onPause()
  }

  override fun onDestroy() {
    networkMonitor.stop()
    activeWebView = null
    super.onDestroy()
  }
}
