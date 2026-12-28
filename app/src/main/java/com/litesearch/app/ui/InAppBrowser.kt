package com.litesearch.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.util.Base64
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.litesearch.app.browser.BrowserUtils
import com.litesearch.app.data.LocalAppStrings
import com.litesearch.app.download.DownloadFiles
import com.litesearch.app.download.DownloadService
import com.litesearch.app.download.DownloadSaver
import com.litesearch.app.download.DownloadStatus
import com.litesearch.app.download.DownloadStore
import com.litesearch.app.download.DownloadTask
import com.litesearch.app.download.DownloadUtils
import com.litesearch.app.download.OpenFileResult
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

private class WebViewHolder {
    var webView: WebView? = null
}

private class PendingBlobRequest(
    val fileName: String,
    val mimeType: String,
    val referer: String?
)

private class BlobDownloadBridge(
    private val context: Context,
    private val pending: ConcurrentHashMap<String, PendingBlobRequest>,
    private val onResult: (Boolean) -> Unit
) {
    @JavascriptInterface
    fun onBlob(id: String, mime: String, base64: String) {
        val request = pending.remove(id) ?: return
        Thread {
            val ok = runCatching {
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                val finalMime = mime.ifBlank { request.mimeType }.ifBlank { "application/octet-stream" }
                val saved = DownloadSaver.saveBytesToDownloads(context, bytes, request.fileName, finalMime)
                DownloadStore.add(
                    DownloadTask(
                        url = request.referer ?: "blob:",
                        finalUrl = request.referer ?: "blob:",
                        fileName = saved.fileName,
                        mimeType = finalMime,
                        status = DownloadStatus.COMPLETED,
                        downloadedBytes = bytes.size.toLong(),
                        totalBytes = bytes.size.toLong(),
                        savedUri = saved.uri,
                        savedPath = saved.path
                    )
                )
                true
            }.getOrDefault(false)
            Handler(Looper.getMainLooper()).post { onResult(ok) }
        }.start()
    }

    @JavascriptInterface
    fun onBlobError(id: String) {
        pending.remove(id)
        Handler(Looper.getMainLooper()).post { onResult(false) }
    }
}

private fun decodeDataUrl(dataUrl: String): Pair<ByteArray, String>? {
    val comma = dataUrl.indexOf(',')
    if (comma < 0) return null
    val header = dataUrl.substring(5, comma)
    val payload = dataUrl.substring(comma + 1)
    val tokens = header.split(';')
    val mimeType = tokens.firstOrNull()?.trim()?.ifBlank { "text/plain" } ?: "text/plain"
    val isBase64 = tokens.any { it.trim().equals("base64", ignoreCase = true) }
    return runCatching {
        val bytes = if (isBase64) {
            Base64.decode(payload, Base64.DEFAULT)
        } else {
            Uri.decode(payload).toByteArray(Charsets.UTF_8)
        }
        bytes to mimeType
    }.getOrNull()
}

private fun showToast(context: Context, message: String) {
    Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
}

private fun saveInlineBytesAsync(
    context: Context,
    bytes: ByteArray,
    fileName: String,
    mimeType: String,
    sourceUrl: String,
    onResult: (Boolean) -> Unit
) {
    Thread {
        val ok = runCatching {
            val safeMime = mimeType.ifBlank { "application/octet-stream" }
            val saved = DownloadSaver.saveBytesToDownloads(context, bytes, fileName, safeMime)
            DownloadStore.add(
                DownloadTask(
                    url = sourceUrl,
                    finalUrl = sourceUrl,
                    fileName = saved.fileName,
                    mimeType = safeMime,
                    status = DownloadStatus.COMPLETED,
                    downloadedBytes = bytes.size.toLong(),
                    totalBytes = bytes.size.toLong(),
                    savedUri = saved.uri,
                    savedPath = saved.path
                )
            )
            true
        }.getOrDefault(false)
        Handler(Looper.getMainLooper()).post { onResult(ok) }
    }.start()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppBrowserScreen(
    url: String,
    searchUrlForQuery: (String) -> String,
    onClose: () -> Unit,
    onOpenExternal: (String) -> Unit
) {
    val context = LocalContext.current
    val s = LocalAppStrings.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val tasks by DownloadStore.tasks.collectAsStateWithLifecycle()
    val activeDownloads = tasks.count { it.isActive }

    val webViewHolder = remember { WebViewHolder() }
    val pendingBlobDownloads = remember { ConcurrentHashMap<String, PendingBlobRequest>() }
    val addressFocusRequester = remember { FocusRequester() }

    var currentUrl by remember { mutableStateOf(url) }
    var pageTitle by remember { mutableStateOf("") }
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var isEditingAddress by remember { mutableStateOf(false) }
    var addressField by remember { mutableStateOf(TextFieldValue(url)) }
    var showMenu by remember { mutableStateOf(false) }
    var showDownloads by remember { mutableStateOf(false) }
    var desktopMode by remember { mutableStateOf(false) }
    var defaultUserAgent by remember { mutableStateOf<String?>(null) }
    var pendingDeleteTask by remember { mutableStateOf<DownloadTask?>(null) }
    var fileChooserCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val inlineNotifier = rememberUpdatedState<(Boolean) -> Unit> { ok ->
        showToast(context, if (ok) s.savedToDownload else s.downloadFailed)
    }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = fileChooserCallback
        fileChooserCallback = null
        val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        callback?.onReceiveValue(uris)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val ensureDownloadPermissions: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                runCatching { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
        } else if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                runCatching { storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) }
            }
        }
    }

    val handleDownload: (String, String?, String?, String?, String?) -> Unit =
        { requestUrl, contentDisposition, mimeType, userAgent, referer ->
            when {
                requestUrl.startsWith("data:", ignoreCase = true) -> {
                    val decoded = decodeDataUrl(requestUrl)
                    if (decoded == null) {
                        showToast(context, s.downloadFailed)
                    } else {
                        val hint = DownloadUtils.parseContentDisposition(contentDisposition)
                        val fileName = hint ?: DownloadUtils.chooseFileName(
                            suggestedName = pageTitle.takeIf { it.isNotBlank() },
                            contentDisposition = null,
                            finalUrl = "",
                            mimeType = decoded.second
                        )
                        saveInlineBytesAsync(
                            context = context.applicationContext,
                            bytes = decoded.first,
                            fileName = fileName,
                            mimeType = decoded.second,
                            sourceUrl = "data:",
                            onResult = { ok -> inlineNotifier.value(ok) }
                        )
                    }
                }
                requestUrl.startsWith("blob:", ignoreCase = true) -> {
                    val target = webViewHolder.webView
                    if (target == null) {
                        showToast(context, s.downloadFailed)
                    } else {
                        val id = UUID.randomUUID().toString()
                        val hint = DownloadUtils.parseContentDisposition(contentDisposition)
                        val fallbackTitle = pageTitle.takeIf { it.isNotBlank() }
                        val fileName = hint ?: DownloadUtils.chooseFileName(
                            suggestedName = fallbackTitle,
                            contentDisposition = null,
                            finalUrl = "",
                            mimeType = mimeType
                        )
                        pendingBlobDownloads[id] = PendingBlobRequest(
                            fileName = fileName,
                            mimeType = mimeType.orEmpty(),
                            referer = target.url ?: referer
                        )
                        val script = """
                            (function(){
                              var id = ${JSONObject.quote(id)};
                              fetch(${JSONObject.quote(requestUrl)}).then(function(r){return r.blob();}).then(function(b){
                                var fr = new FileReader();
                                fr.onload = function(){
                                  var s = String(fr.result || '');
                                  var i = s.indexOf(',');
                                  window.LiteSearchDownloader.onBlob(id, b.type || '', i >= 0 ? s.substring(i + 1) : '');
                                };
                                fr.onerror = function(){ window.LiteSearchDownloader.onBlobError(id); };
                                fr.readAsDataURL(b);
                              }).catch(function(e){ window.LiteSearchDownloader.onBlobError(id); });
                            })();
                        """.trimIndent()
                        target.evaluateJavascript(script, null)
                        showToast(context, s.downloadStarted)
                    }
                }
                BrowserUtils.isHttpOrHttps(requestUrl) -> {
                    ensureDownloadPermissions()
                    val hint = DownloadUtils.parseContentDisposition(contentDisposition)
                    DownloadService.enqueue(
                        context = context.applicationContext,
                        url = requestUrl,
                        fileNameHint = hint,
                        mimeType = mimeType?.takeIf { it.isNotBlank() },
                        referer = referer ?: webViewHolder.webView?.url,
                        userAgent = userAgent?.takeIf { it.isNotBlank() }
                            ?: webViewHolder.webView?.settings?.userAgentString
                    )
                    showToast(context, s.downloadStarted)
                }
                else -> showToast(context, s.downloadFailed)
            }
        }
    val latestHandleDownload = rememberUpdatedState(handleDownload)

    val submitAddress: () -> Unit = {
        val target = BrowserUtils.resolveAddressInput(addressField.text, searchUrlForQuery)
        if (target != null) {
            isEditingAddress = false
            focusManager.clearFocus()
            keyboard?.hide()
            if (BrowserUtils.isHttpOrHttps(target) || target.startsWith("about:", ignoreCase = true)) {
                pageError = null
                isLoading = true
                progress = 0
                webViewHolder.webView?.loadUrl(target)
            } else {
                BrowserUtils.openExternal(context.applicationContext, target)
            }
        }
    }

    val beginAddressEdit: () -> Unit = {
        showMenu = false
        addressField = TextFieldValue(currentUrl, selection = TextRange(0, currentUrl.length))
        isEditingAddress = true
    }

    val reloadPage: () -> Unit = {
        val wv = webViewHolder.webView
        if (wv != null) {
            pageError = null
            isLoading = true
            if (wv.url.isNullOrBlank()) wv.loadUrl(currentUrl) else wv.reload()
        }
    }

    val navigateBack: () -> Unit = {
        val wv = webViewHolder.webView
        if (wv != null && wv.canGoBack()) wv.goBack() else onClose()
    }

    val handleBack: () -> Unit = {
        when {
            pendingDeleteTask != null -> pendingDeleteTask = null
            showDownloads -> showDownloads = false
            showMenu -> showMenu = false
            isEditingAddress -> {
                isEditingAddress = false
                focusManager.clearFocus()
                keyboard?.hide()
            }
            else -> navigateBack()
        }
    }
    BackHandler(onBack = handleBack)

    LaunchedEffect(isEditingAddress) {
        if (isEditingAddress) {
            runCatching { addressFocusRequester.requestFocus() }
            keyboard?.show()
        }
    }

    LaunchedEffect(currentUrl, isEditingAddress) {
        if (!isEditingAddress) {
            addressField = TextFieldValue(currentUrl)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val wv = webViewHolder.webView
            webViewHolder.webView = null
            runCatching {
                wv?.stopLoading()
                wv?.destroy()
            }
            runCatching { CookieManager.getInstance().flush() }
        }
    }

    AppBackdropContainer(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top bar: close, address pill, overflow menu
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    AddressBar(
                        modifier = Modifier.weight(1f),
                        isEditing = isEditingAddress,
                        fieldValue = addressField,
                        displayUrl = currentUrl,
                        placeholder = s.addressPlaceholder,
                        focusRequester = addressFocusRequester,
                        onFieldChange = { addressField = it },
                        onBeginEdit = beginAddressEdit,
                        onCancelEdit = {
                            isEditingAddress = false
                            focusManager.clearFocus()
                            keyboard?.hide()
                        },
                        onSubmit = submitAddress
                    )

                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        BrowserMenu(
                            expanded = showMenu,
                            desktopMode = desktopMode,
                            onDismiss = { showMenu = false },
                            onShare = {
                                showMenu = false
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, currentUrl)
                                }
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(send, s.share)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            },
                            onCopyLink = {
                                showMenu = false
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("URL", currentUrl))
                                showToast(context, s.copied)
                            },
                            onOpenExternal = {
                                showMenu = false
                                onOpenExternal(currentUrl)
                            },
                            onToggleDesktop = {
                                showMenu = false
                                desktopMode = !desktopMode
                                val wv = webViewHolder.webView
                                val original = defaultUserAgent
                                if (wv != null && original != null) {
                                    wv.settings.userAgentString =
                                        if (desktopMode) DESKTOP_USER_AGENT else original
                                    wv.reload()
                                }
                            }
                        )
                    }
                }

                if (isLoading) {
                    if (progress in 1..99) {
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = Color.Transparent
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = Color.Transparent
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    databaseEnabled = true
                                    loadWithOverviewMode = true
                                    useWideViewPort = true
                                    builtInZoomControls = true
                                    displayZoomControls = false
                                    setSupportZoom(true)
                                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                    allowFileAccess = false
                                    allowContentAccess = true
                                    allowFileAccessFromFileURLs = false
                                    allowUniversalAccessFromFileURLs = false
                                    setSupportMultipleWindows(true)
                                    javaScriptCanOpenWindowsAutomatically = false
                                }
                                defaultUserAgent = settings.userAgentString
                                val cookies = CookieManager.getInstance()
                                cookies.setAcceptCookie(true)
                                cookies.setAcceptThirdPartyCookies(this, true)
                                addJavascriptInterface(
                                    BlobDownloadBridge(
                                        context = ctx.applicationContext,
                                        pending = pendingBlobDownloads,
                                        onResult = { ok -> inlineNotifier.value(ok) }
                                    ),
                                    "LiteSearchDownloader"
                                )
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val target = request?.url?.toString() ?: return false
                                        return when {
                                            BrowserUtils.isHttpOrHttps(target) ||
                                                target.startsWith("about:", ignoreCase = true) -> false
                                            else -> {
                                                BrowserUtils.openExternal(ctx.applicationContext, target)
                                                true
                                            }
                                        }
                                    }

                                    override fun onPageStarted(view: WebView?, pageUrl: String?, favicon: Bitmap?) {
                                        isLoading = true
                                        pageError = null
                                        if (!pageUrl.isNullOrBlank() && pageUrl != "about:blank") {
                                            currentUrl = pageUrl
                                        }
                                        canGoBack = view?.canGoBack() == true
                                        canGoForward = view?.canGoForward() == true
                                    }

                                    override fun onPageFinished(view: WebView?, pageUrl: String?) {
                                        isLoading = false
                                        progress = 100
                                        if (!pageUrl.isNullOrBlank() && pageUrl != "about:blank") {
                                            currentUrl = pageUrl
                                        }
                                        canGoBack = view?.canGoBack() == true
                                        canGoForward = view?.canGoForward() == true
                                        val title = view?.title?.trim().orEmpty()
                                        if (title.isNotEmpty() && title != "about:blank") {
                                            pageTitle = title
                                        }
                                    }

                                    override fun doUpdateVisitedHistory(view: WebView?, pageUrl: String?, isReload: Boolean) {
                                        if (!pageUrl.isNullOrBlank()) currentUrl = pageUrl
                                        canGoBack = view?.canGoBack() == true
                                        canGoForward = view?.canGoForward() == true
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        if (request?.isForMainFrame == true) {
                                            isLoading = false
                                            progress = 0
                                            pageError = error?.description?.toString()?.takeIf { it.isNotBlank() }
                                                ?: error?.errorCode?.toString()
                                                ?: "ERR"
                                        }
                                    }
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        progress = newProgress
                                        isLoading = newProgress < 100
                                    }

                                    override fun onReceivedTitle(view: WebView?, title: String?) {
                                        val trimmed = title?.trim().orEmpty()
                                        if (trimmed.isNotEmpty() && trimmed != "about:blank") {
                                            pageTitle = trimmed
                                        }
                                    }

                                    override fun onCreateWindow(
                                        view: WebView?,
                                        isDialog: Boolean,
                                        isUserGesture: Boolean,
                                        resultMsg: Message?
                                    ): Boolean {
                                        val main = view ?: return false
                                        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                        val popup = WebView(main.context)
                                        var finished = false
                                        fun takeOver(target: String?) {
                                            if (finished) return
                                            finished = true
                                            if (!target.isNullOrBlank() && target != "about:blank") {
                                                main.loadUrl(target)
                                                currentUrl = target
                                            }
                                            runCatching { popup.stopLoading() }
                                            runCatching { popup.destroy() }
                                        }
                                        popup.webViewClient = object : WebViewClient() {
                                            override fun shouldOverrideUrlLoading(
                                                popupView: WebView?,
                                                request: WebResourceRequest?
                                            ): Boolean {
                                                takeOver(request?.url?.toString())
                                                return true
                                            }

                                            override fun onPageStarted(
                                                popupView: WebView?,
                                                pageUrl: String?,
                                                favicon: Bitmap?
                                            ) {
                                                if (!pageUrl.isNullOrBlank() && pageUrl != "about:blank") {
                                                    takeOver(pageUrl)
                                                }
                                            }
                                        }
                                        transport.webView = popup
                                        resultMsg.sendToTarget()
                                        Handler(Looper.getMainLooper()).postDelayed({ takeOver(null) }, 5_000L)
                                        return true
                                    }

                                    override fun onShowFileChooser(
                                        webView: WebView?,
                                        filePathCallback: ValueCallback<Array<Uri>>?,
                                        fileChooserParams: FileChooserParams?
                                    ): Boolean {
                                        fileChooserCallback?.onReceiveValue(null)
                                        fileChooserCallback = filePathCallback
                                        return try {
                                            val intent = fileChooserParams?.createIntent()
                                                ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                                                    addCategory(Intent.CATEGORY_OPENABLE)
                                                    type = "*/*"
                                                }
                                            fileChooserLauncher.launch(intent)
                                            true
                                        } catch (_: Exception) {
                                            fileChooserCallback = null
                                            filePathCallback?.onReceiveValue(null)
                                            false
                                        }
                                    }
                                }
                                setDownloadListener { downloadUrl, userAgent, contentDisposition, mimetype, _ ->
                                    latestHandleDownload.value(
                                        downloadUrl,
                                        contentDisposition,
                                        mimetype,
                                        userAgent,
                                        this.url
                                    )
                                }
                                webViewHolder.webView = this
                                loadUrl(url)
                            }
                        }
                    )

                    pageError?.let { message ->
                        BrowserErrorOverlay(
                            message = message,
                            onRetry = reloadPage
                        )
                    }
                }

                // Bottom navigation bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AdaptiveSurface(
                        shape = RoundedCornerShape(50),
                        blurRadius = 10.dp,
                        refractionHeight = 10.dp,
                        refractionAmount = 22.dp,
                        nativeElevation = 2.dp,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            BrowserBarButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                enabled = canGoBack,
                                onClick = navigateBack
                            )
                            BrowserBarButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                                enabled = canGoForward,
                                onClick = { webViewHolder.webView?.goForward() }
                            )
                            BrowserBarButton(
                                icon = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                enabled = true,
                                onClick = {
                                    if (isLoading) {
                                        webViewHolder.webView?.stopLoading()
                                        isLoading = false
                                    } else {
                                        reloadPage()
                                    }
                                }
                            )
                            Box {
                                BrowserBarButton(
                                    icon = Icons.Rounded.Download,
                                    enabled = true,
                                    onClick = { showDownloads = true }
                                )
                                if (activeDownloads > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = (-2).dp, y = 2.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = if (activeDownloads > 99) "99+" else activeDownloads.toString(),
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Downloads sheet overlay
            if (showDownloads) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.38f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { showDownloads = false }
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { }
                ) {
                    DownloadsSheet(
                        tasks = tasks,
                        onClose = { showDownloads = false },
                        onPause = { DownloadService.pause(context, it) },
                        onResume = { DownloadService.resume(context, it) },
                        onCancel = { DownloadService.cancel(context, it) },
                        onDelete = { pendingDeleteTask = it },
                        onOpen = { task ->
                            when (DownloadFiles.openSavedFile(context, task)) {
                                OpenFileResult.OPENED -> Unit
                                OpenFileResult.NEED_INSTALL_PERMISSION -> showToast(
                                    context,
                                    s.installPermissionHint
                                )
                                OpenFileResult.FAILED -> showToast(context, s.downloadFailed)
                            }
                        }
                    )
                }
            }
        }
    }

    pendingDeleteTask?.let { task ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTask = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(text = s.delete, style = MaterialTheme.typography.titleMedium)
            },
            text = {
                Column {
                    Text(
                        text = task.fileName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = s.deleteDownloadMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTask = null }) { Text(s.cancel) }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        DownloadService.delete(context, task.id)
                        pendingDeleteTask = null
                    }
                ) {
                    Text(
                        text = s.delete,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }
}

@Composable
private fun AddressBar(
    modifier: Modifier,
    isEditing: Boolean,
    fieldValue: TextFieldValue,
    displayUrl: String,
    placeholder: String,
    focusRequester: FocusRequester,
    onFieldChange: (TextFieldValue) -> Unit,
    onBeginEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onSubmit: () -> Unit
) {
    AdaptiveSurface(
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(50),
        blurRadius = 8.dp,
        refractionHeight = 8.dp,
        refractionAmount = 16.dp,
        nativeBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        onClick = if (isEditing) null else onBeginEdit
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isEditing) {
                BasicTextField(
                    value = fieldValue,
                    onValueChange = onFieldChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (fieldValue.text.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                    maxLines = 1
                                )
                            }
                            innerTextField()
                        }
                    }
                )
                IconButton(onClick = onCancelEdit, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
            } else {
                val secure = displayUrl.startsWith("https://", ignoreCase = true)
                Icon(
                    imageVector = if (secure) Icons.Rounded.Lock else Icons.Rounded.Public,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = displayAddress(displayUrl),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun displayAddress(url: String): String {
    return url
        .removePrefix("https://")
        .removePrefix("http://")
        .removePrefix("www.")
        .trimEnd('/')
        .ifEmpty { url }
}

@Composable
private fun BrowserMenu(
    expanded: Boolean,
    desktopMode: Boolean,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onCopyLink: () -> Unit,
    onOpenExternal: () -> Unit,
    onToggleDesktop: () -> Unit
) {
    val s = LocalAppStrings.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        BrowserMenuRow(icon = Icons.Rounded.Share, label = s.share, onClick = onShare)
        BrowserMenuRow(icon = Icons.Rounded.ContentCopy, label = s.copyLink, onClick = onCopyLink)
        BrowserMenuRow(icon = Icons.Rounded.OpenInBrowser, label = s.openExternalBrowser, onClick = onOpenExternal)
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
        BrowserMenuRow(
            icon = Icons.Rounded.DesktopWindows,
            label = s.desktopSite,
            selected = desktopMode,
            onClick = onToggleDesktop
        )
    }
}

@Composable
private fun BrowserMenuRow(
    icon: ImageVector,
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        },
        trailingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            null
        },
        onClick = onClick
    )
}

@Composable
private fun BrowserBarButton(
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(42.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 0.9f else 0.28f),
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun BrowserErrorOverlay(
    message: String,
    onRetry: () -> Unit
) {
    val s = LocalAppStrings.current
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = s.pageLoadFailed,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (message.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            TextButton(onClick = onRetry) {
                Text(s.retry, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun DownloadsSheet(
    tasks: List<DownloadTask>,
    onClose: () -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onDelete: (DownloadTask) -> Unit,
    onOpen: (DownloadTask) -> Unit
) {
    val s = LocalAppStrings.current
    AdaptiveSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        blurRadius = 16.dp,
        refractionHeight = 8.dp,
        refractionAmount = 16.dp,
        nativeElevation = 6.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = s.downloads,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (tasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = s.noDownloads,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 8.dp)
                ) {
                    items(tasks, key = { it.id }) { task ->
                        DownloadRow(
                            task = task,
                            onPause = onPause,
                            onResume = onResume,
                            onCancel = onCancel,
                            onDelete = onDelete,
                            onOpen = onOpen
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadRow(
    task: DownloadTask,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onDelete: (DownloadTask) -> Unit,
    onOpen: (DownloadTask) -> Unit
) {
    val s = LocalAppStrings.current
    val completed = task.status == DownloadStatus.COMPLETED
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (completed) Modifier.clickable { onOpen(task) } else Modifier)
            .padding(start = 16.dp, end = 4.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val icon = when (task.status) {
            DownloadStatus.COMPLETED -> Icons.Rounded.DownloadDone
            DownloadStatus.FAILED -> Icons.Rounded.ErrorOutline
            DownloadStatus.PAUSED -> Icons.Rounded.Pause
            else -> Icons.AutoMirrored.Rounded.InsertDriveFile
        }
        val iconTint = when (task.status) {
            DownloadStatus.COMPLETED -> MaterialTheme.colorScheme.primary
            DownloadStatus.FAILED -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.fileName,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            val statusText = when (task.status) {
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> buildDownloadingStatus(task)
                DownloadStatus.PAUSED -> "${s.paused} · ${progressText(task)}"
                DownloadStatus.COMPLETED -> "${s.completed} · ${DownloadUtils.formatBytes(
                    if (task.totalBytes > 0L) task.totalBytes else task.downloadedBytes
                )}"
                DownloadStatus.FAILED -> task.error?.takeIf { it.isNotBlank() } ?: s.downloadFailed
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = if (task.status == DownloadStatus.FAILED) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (task.status == DownloadStatus.DOWNLOADING ||
                task.status == DownloadStatus.QUEUED ||
                task.status == DownloadStatus.PAUSED
            ) {
                Spacer(modifier = Modifier.height(6.dp))
                val fraction = task.progressFraction
                val barModifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                if (fraction != null) {
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = barModifier,
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                } else if (task.status != DownloadStatus.PAUSED) {
                    LinearProgressIndicator(
                        modifier = barModifier,
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(4.dp))
        when (task.status) {
            DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                IconButton(onClick = { onPause(task.id) }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = s.pauseDownload,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = { onCancel(task.id) }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = s.cancel,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            DownloadStatus.PAUSED, DownloadStatus.FAILED -> {
                IconButton(onClick = { onResume(task.id) }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (task.status == DownloadStatus.FAILED) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow,
                        contentDescription = if (task.status == DownloadStatus.FAILED) s.retry else s.resumeDownload,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = { onDelete(task) }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = s.delete,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            DownloadStatus.COMPLETED -> {
                IconButton(onClick = { onDelete(task) }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = s.delete,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun buildDownloadingStatus(task: DownloadTask): String {
    val parts = mutableListOf<String>()
    val fraction = task.progressFraction
    if (fraction != null) {
        parts.add("${(fraction * 100f).toInt().coerceIn(0, 100)}%")
    }
    parts.add(progressText(task))
    val speed = DownloadUtils.formatSpeed(task.speedBytesPerSec)
    if (speed.isNotEmpty()) parts.add(speed)
    return parts.joinToString(" · ")
}

private fun progressText(task: DownloadTask): String {
    val downloaded = DownloadUtils.formatBytes(task.downloadedBytes)
    return if (task.totalBytes > 0L) {
        "$downloaded / ${DownloadUtils.formatBytes(task.totalBytes)}"
    } else {
        downloaded
    }
}
