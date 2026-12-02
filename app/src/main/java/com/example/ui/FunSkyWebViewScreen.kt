package com.example.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Message
import android.provider.MediaStore
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.util.CacheCleaner
import com.example.util.DownloadHelper
import com.example.util.NetworkMonitor
import com.example.util.ThemeColorParser
import com.example.util.UserAgentBuilder
import com.example.webview.FunSkyJsBridge
import com.example.webview.ServiceWorkerUaHelper
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val HOME_URL = "https://funsky.top"

@OptIn(ExperimentalLayoutApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FunSkyWebViewScreen(
  networkMonitor: NetworkMonitor,
  onWebViewReady: (WebView) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val view = LocalView.current
  val coroutineScope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val isOnline by networkMonitor.isOnline.collectAsStateWithLifecycle()
  var isOfflineError by rememberSaveable { mutableStateOf(!networkMonitor.checkCurrentConnectivity()) }
  var showSplash by rememberSaveable { mutableStateOf(networkMonitor.checkCurrentConnectivity()) }
  var pendingUrl by rememberSaveable { mutableStateOf(HOME_URL) }
  var canGoBack by remember { mutableStateOf(false) }
  var metaThemeColor by remember { mutableStateOf<Color?>(null) }
  var pageBgColor by remember { mutableStateOf<Color?>(null) }

  var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
  var pendingCameraFile by remember { mutableStateOf<File?>(null) }

  val defaultBarColor = MaterialTheme.colorScheme.background
  val targetBarColor = if (showSplash) Color.White else (metaThemeColor ?: defaultBarColor)
  val animatedBarColor by
    animateColorAsState(
      targetValue = targetBarColor,
      animationSpec = tween(durationMillis = 250),
      label = "MetaThemeBarColor",
    )
  val useLightSystemBarIcons = animatedBarColor.luminance() > 0.5f

  SideEffect {
    val window = (view.context as? Activity)?.window
    if (window != null) {
      val insetsController = WindowCompat.getInsetsController(window, view)
      insetsController.isAppearanceLightStatusBars = useLightSystemBarIcons
      insetsController.isAppearanceLightNavigationBars = useLightSystemBarIcons
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        @Suppress("DEPRECATION")
        window.statusBarColor = animatedBarColor.toArgb()
        @Suppress("DEPRECATION")
        window.navigationBarColor = animatedBarColor.toArgb()
      }
    }
  }

  val fileChooserLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
      val callback = pendingFileCallback
      pendingFileCallback = null

      if (callback == null) {
        pendingCameraUri = null
        pendingCameraFile = null
        return@rememberLauncherForActivityResult
      }

      val uris =
        if (result.resultCode == Activity.RESULT_OK) {
          extractSelectedUris(result.data, pendingCameraUri, pendingCameraFile)
        } else {
          null
        }

      pendingCameraUri = null
      pendingCameraFile = null
      callback.onReceiveValue(uris)
    }

  val userAgent = remember(context) { UserAgentBuilder.build(context) }
  val pageHookScript = remember(userAgent) { FunSkyJsBridge.buildPageHookScript(userAgent) }
  val extraHeaders = remember(userAgent) { mapOf("User-Agent" to userAgent) }

  val jsBridge = remember {
    FunSkyJsBridge(
      onThemeColor = { rawColor ->
        val parsed = ThemeColorParser.parseCssColor(rawColor)
        coroutineScope.launch(Dispatchers.Main) { metaThemeColor = parsed }
      },
      onPageBgColor = { rawColor ->
        val parsed = ThemeColorParser.parseCssColor(rawColor)
        if (parsed != null) {
          coroutineScope.launch(Dispatchers.Main) { pageBgColor = parsed }
        }
      },
      onSaveDataUri = { dataUri, fileName, mimeType ->
        coroutineScope.launch {
          val result =
            withContext(Dispatchers.IO) {
              DownloadHelper.saveDataUriToFunSkyDownloads(
                context = context,
                dataUri = dataUri,
                suggestedName = fileName,
                fallbackMimeType = mimeType,
              )
            }
          snackbarHostState.showSnackbar(result.message)
        }
      },
    )
  }

  val webView = remember {
    ServiceWorkerUaHelper.configure(userAgent)
    WebView(context).apply {
      layoutParams =
        ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT,
        )
      isHorizontalScrollBarEnabled = false
      overScrollMode = View.OVER_SCROLL_NEVER

      settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        cacheMode = WebSettings.LOAD_DEFAULT
        loadsImagesAutomatically = true
        useWideViewPort = true
        loadWithOverviewMode = true
        builtInZoomControls = true
        displayZoomControls = false
        setSupportZoom(true)
        allowFileAccess = true
        allowContentAccess = true
        javaScriptCanOpenWindowsAutomatically = true
        setSupportMultipleWindows(true)
        mediaPlaybackRequiresUserGesture = false
        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        userAgentString = userAgent
      }

      val wv = this
      CookieManager.getInstance().apply {
        setAcceptCookie(true)
        setAcceptThirdPartyCookies(wv, true)
      }

      addJavascriptInterface(jsBridge, FunSkyJsBridge.BRIDGE_NAME)

      setDownloadListener { url, ua, contentDisposition, mimetype, _ ->
        val resolvedName = DownloadHelper.resolveFileName(url, contentDisposition, mimetype)
        when {
          url.startsWith("blob:", ignoreCase = true) -> {
            val jsCall =
              "window.__funskyDownloadBlob && window.__funskyDownloadBlob(" +
                "${JSONObject.quote(url)}, ${JSONObject.quote(resolvedName)}, ${JSONObject.quote(mimetype ?: "")});"
            evaluateJavascript(jsCall, null)
          }
          url.startsWith("data:", ignoreCase = true) -> {
            coroutineScope.launch {
              val result =
                withContext(Dispatchers.IO) {
                  DownloadHelper.saveDataUriToFunSkyDownloads(
                    context = context,
                    dataUri = url,
                    suggestedName = resolvedName,
                    fallbackMimeType = mimetype,
                  )
                }
              snackbarHostState.showSnackbar(result.message)
            }
          }
          else -> {
            val result =
              DownloadHelper.enqueueHttpDownload(
                context = context,
                url = url,
                userAgent = ua.ifBlank { userAgent },
                contentDisposition = contentDisposition,
                mimeType = mimetype,
              )
            coroutineScope.launch { snackbarHostState.showSnackbar(result.message) }
          }
        }
      }

      webViewClient =
        object : WebViewClient() {
          override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?,
          ): Boolean {
            val uri = request?.url ?: return false
            val scheme = uri.scheme?.lowercase().orEmpty()
            if (scheme == "http" || scheme == "https" || scheme == "blob" || scheme == "data") {
              if (request.isForMainFrame && !networkMonitor.checkCurrentConnectivity()) {
                pendingUrl = uri.toString()
                isOfflineError = true
                return true
              }
              return false
            }
            return openExternalUri(context, uri)
          }

          override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            if (!url.isNullOrBlank() && url != "about:blank") {
              pendingUrl = url
            }
            canGoBack = view?.canGoBack() == true
            view?.evaluateJavascript(pageHookScript, null)
          }

          override fun onPageCommitVisible(view: WebView?, url: String?) {
            super.onPageCommitVisible(view, url)
            view?.evaluateJavascript(pageHookScript, null)
          }

          override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            if (!url.isNullOrBlank() && url != "about:blank") {
              pendingUrl = url
              isOfflineError = false
              showSplash = false
            }
            canGoBack = view?.canGoBack() == true
            view?.evaluateJavascript(pageHookScript, null)
          }

          override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
            super.doUpdateVisitedHistory(view, url, isReload)
            canGoBack = view?.canGoBack() == true
            view?.evaluateJavascript(pageHookScript, null)
          }

          override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?,
          ) {
            super.onReceivedError(view, request, error)
            if (request?.isForMainFrame == true) {
              val errorCode = error?.errorCode ?: ERROR_UNKNOWN
              val isConnectivityFailure =
                !networkMonitor.checkCurrentConnectivity() ||
                  errorCode == ERROR_HOST_LOOKUP ||
                  errorCode == ERROR_CONNECT ||
                  errorCode == ERROR_TIMEOUT ||
                  errorCode == ERROR_IO ||
                  errorCode == ERROR_PROXY_AUTHENTICATION ||
                  errorCode == ERROR_UNKNOWN
              if (isConnectivityFailure) {
                pendingUrl = request.url?.toString() ?: HOME_URL
                isOfflineError = true
                showSplash = false
              }
            }
          }
        }

      webChromeClient =
        object : WebChromeClient() {
          override fun onCreateWindow(
            view: WebView?,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message?,
          ): Boolean {
            val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
            val tempWebView = WebView(context)
            tempWebView.webViewClient =
              object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                  innerView: WebView?,
                  request: WebResourceRequest?,
                ): Boolean {
                  val targetUri = request?.url ?: return true
                  val scheme = targetUri.scheme?.lowercase().orEmpty()
                  if (scheme == "http" || scheme == "https") {
                    view?.loadUrl(targetUri.toString())
                  } else {
                    openExternalUri(context, targetUri)
                  }
                  tempWebView.destroy()
                  return true
                }
              }
            transport.webView = tempWebView
            resultMsg.sendToTarget()
            return true
          }

          override fun onShowFileChooser(
            webView: WebView?,
            filePathCallback: ValueCallback<Array<Uri>>?,
            fileChooserParams: FileChooserParams?,
          ): Boolean {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = filePathCallback

            val chooserResult = createFileUploadChooser(context, fileChooserParams)
            pendingCameraUri = chooserResult.cameraUri
            pendingCameraFile = chooserResult.cameraFile

            return try {
              fileChooserLauncher.launch(chooserResult.intent)
              true
            } catch (_: ActivityNotFoundException) {
              pendingFileCallback?.onReceiveValue(null)
              pendingFileCallback = null
              pendingCameraUri = null
              pendingCameraFile = null
              coroutineScope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.upload_error))
              }
              false
            }
          }
        }
    }
  }

  LaunchedEffect(webView) {
    onWebViewReady(webView)
    if (networkMonitor.checkCurrentConnectivity()) {
      isOfflineError = false
      if (webView.url.isNullOrBlank()) {
        webView.loadUrl(HOME_URL, extraHeaders)
      }
    } else {
      isOfflineError = true
      showSplash = false
    }
  }

  LaunchedEffect(isOnline) {
    if (isOnline && isOfflineError) {
      isOfflineError = false
      showSplash = true
      webView.loadUrl(pendingUrl.ifBlank { HOME_URL }, extraHeaders)
    }
  }

  LaunchedEffect(webView) {
    while (true) {
      val remainingMs = CacheCleaner.remainingMillisUntilNextClean(context)
      if (remainingMs > 0L) {
        delay(remainingMs)
      }
      CacheCleaner.cleanNow(context, webView)
    }
  }

  DisposableEffect(webView) {
    onDispose {
      pendingFileCallback?.onReceiveValue(null)
      pendingFileCallback = null
      webView.stopLoading()
      webView.destroy()
    }
  }

  BackHandler(enabled = canGoBack && !isOfflineError) {
    if (webView.canGoBack()) {
      webView.goBack()
    }
  }

  val density = LocalDensity.current
  val imeTargetBottomPx = WindowInsets.imeAnimationTarget.getBottom(density)
  val imeVisible = WindowInsets.isImeVisible
  val navBarBottomPx = WindowInsets.navigationBars.getBottom(density)

  var settledImeBottomPx by remember { mutableIntStateOf(0) }

  LaunchedEffect(imeVisible, imeTargetBottomPx, navBarBottomPx) {
    if (!imeVisible) {
      settledImeBottomPx = 0
    } else {
      delay(220)
      val rootImeBottom =
        ViewCompat.getRootWindowInsets(view)
          ?.getInsets(WindowInsetsCompat.Type.ime())
          ?.bottom ?: 0
      val target = maxOf(imeTargetBottomPx, rootImeBottom)
      if (target > navBarBottomPx) {
        settledImeBottomPx = target
      }
    }
  }

  val keyboardSpacerDp =
    with(density) { (settledImeBottomPx - navBarBottomPx).coerceAtLeast(0).toDp() }
  val spacerBgColor = pageBgColor ?: MaterialTheme.colorScheme.background

  Column(modifier = modifier.fillMaxSize()) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .background(animatedBarColor)
          .windowInsetsTopHeight(WindowInsets.statusBars)
    )

    Box(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
    ) {
      AndroidView(
        factory = { webView },
        modifier = Modifier.fillMaxSize().testTag("funsky_webview"),
      )

      androidx.compose.animation.AnimatedVisibility(
        visible = isOfflineError,
        enter = fadeIn(animationSpec = tween(220)),
        exit = fadeOut(animationSpec = tween(220)),
      ) {
        OfflineErrorScreen(
          isOnline = isOnline,
          onRetry = {
            if (networkMonitor.checkCurrentConnectivity()) {
              isOfflineError = false
              showSplash = true
              webView.loadUrl(pendingUrl.ifBlank { HOME_URL }, extraHeaders)
            }
          },
        )
      }

      androidx.compose.animation.AnimatedVisibility(
        visible = showSplash && !isOfflineError,
        enter = fadeIn(animationSpec = tween(150)),
        exit = fadeOut(animationSpec = tween(220)),
      ) {
        Box(
          modifier = Modifier.fillMaxSize().background(Color.White).testTag("splash_screen"),
          contentAlignment = Alignment.Center,
        ) {
          Image(
            painter = painterResource(id = R.drawable.funsky_logo),
            contentDescription = stringResource(id = R.string.logo_content_description),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(100.dp).clip(CircleShape).testTag("splash_logo"),
          )
        }
      }

      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp),
      )
    }

    if (keyboardSpacerDp > 0.dp) {
      Spacer(
        modifier = Modifier.fillMaxWidth().height(keyboardSpacerDp).background(spacerBgColor)
      )
    }

    Box(
      modifier =
        Modifier.fillMaxWidth()
          .background(animatedBarColor)
          .windowInsetsBottomHeight(WindowInsets.navigationBars)
    )
  }
}

private data class FileChooserLaunchData(
  val intent: Intent,
  val cameraUri: Uri?,
  val cameraFile: File?,
)

private fun createFileUploadChooser(
  context: Context,
  params: WebChromeClient.FileChooserParams?,
): FileChooserLaunchData {
  val allowMultiple = params?.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
  val normalizedMimes = normalizeAcceptTypes(params?.acceptTypes)

  val documentIntent =
    Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
      addCategory(Intent.CATEGORY_OPENABLE)
      type = if (normalizedMimes.size == 1) normalizedMimes.first() else "*/*"
      if (normalizedMimes.size > 1) {
        putExtra(Intent.EXTRA_MIME_TYPES, normalizedMimes.toTypedArray())
      }
      if (allowMultiple) {
        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
      }
    }

  val wantsImageOrAny =
    normalizedMimes.isEmpty() ||
      normalizedMimes.any { it == "*/*" || it.startsWith("image/") } ||
      params?.isCaptureEnabled == true

  var cameraUri: Uri? = null
  var cameraFile: File? = null
  val extraIntents = mutableListOf<Intent>()

  if (wantsImageOrAny) {
    val captureTarget = createCameraCaptureFile(context)
    if (captureTarget != null) {
      cameraFile = captureTarget.first
      cameraUri = captureTarget.second
      val cameraIntent =
        Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
          putExtra(MediaStore.EXTRA_OUTPUT, cameraUri)
          addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      extraIntents.add(cameraIntent)
    }
  }

  val chooserIntent =
    Intent.createChooser(documentIntent, context.getString(R.string.choose_file_title)).apply {
      if (extraIntents.isNotEmpty()) {
        putExtra(Intent.EXTRA_INITIAL_INTENTS, extraIntents.toTypedArray())
      }
    }

  return FileChooserLaunchData(
    intent = chooserIntent,
    cameraUri = cameraUri,
    cameraFile = cameraFile,
  )
}

private fun normalizeAcceptTypes(acceptTypes: Array<String>?): List<String> {
  if (acceptTypes.isNullOrEmpty()) return emptyList()
  val mimeMap = MimeTypeMap.getSingleton()
  val result = linkedSetOf<String>()

  acceptTypes
    .flatMap { it.split(',') }
    .map { it.trim() }
    .filter { it.isNotEmpty() }
    .forEach { token ->
      if (token.contains('/')) {
        result.add(token)
      } else {
        val ext = token.removePrefix(".").lowercase()
        val mime = mimeMap.getMimeTypeFromExtension(ext)
        if (!mime.isNullOrBlank()) {
          result.add(mime)
        }
      }
    }

  return result.toList()
}

private fun createCameraCaptureFile(context: Context): Pair<File, Uri>? {
  return runCatching {
      val capturesDir = File(context.cacheDir, "captures").apply { mkdirs() }
      val tempFile = File.createTempFile("upload_${System.currentTimeMillis()}_", ".jpg", capturesDir)
      val uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
      tempFile to uri
    }
    .getOrNull()
}

private fun extractSelectedUris(
  data: Intent?,
  cameraUri: Uri?,
  cameraFile: File?,
): Array<Uri>? {
  val clipData = data?.clipData
  if (clipData != null && clipData.itemCount > 0) {
    val uris = ArrayList<Uri>(clipData.itemCount)
    for (i in 0 until clipData.itemCount) {
      clipData.getItemAt(i)?.uri?.let { uris.add(it) }
    }
    if (uris.isNotEmpty()) return uris.toTypedArray()
  }

  data?.data?.let { singleUri ->
    return arrayOf(singleUri)
  }

  if (cameraUri != null && cameraFile != null && cameraFile.exists() && cameraFile.length() > 0L) {
    return arrayOf(cameraUri)
  }

  return null
}

private fun openExternalUri(context: Context, uri: Uri): Boolean {
  return try {
    val intent = Intent(Intent.ACTION_VIEW, uri).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    context.startActivity(intent)
    true
  } catch (_: Exception) {
    false
  }
}
