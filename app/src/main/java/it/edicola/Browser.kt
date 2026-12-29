package it.edicola

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayInputStream
import java.net.URI

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(url: String, model: MainViewModel, onClose: () -> Unit) {
    var host by remember { mutableStateOf(runCatching { URI(url).host }.getOrNull().orEmpty()) }
    var block by remember(host) { mutableStateOf(model.adBlockOn(host)) }
    // Letto dai thread di rete del WebView.
    val active = remember { java.util.concurrent.atomic.AtomicBoolean(true) }
    active.set(block)
    var view by remember { mutableStateOf<WebView?>(null) }
    BackHandler { view?.takeIf { it.canGoBack() }?.goBack() ?: onClose() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(host.removePrefix("www."), style = MaterialTheme.typography.titleSmall) },
                navigationIcon = { IconButton(onClose) { Icon(Icons.Default.Close, "Chiudi") } },
                actions = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Blocca pubblicità ", style = MaterialTheme.typography.labelMedium)
                        Switch(block, {
                            block = it
                            active.set(it)
                            model.setAdBlock(host, it)
                            view?.reload()
                        }, Modifier.padding(end = 8.dp))
                    }
                },
            )
        },
    ) { padding ->
        AndroidView(
            modifier = Modifier.padding(padding).fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(v: WebView, request: WebResourceRequest): WebResourceResponse? =
                            if (active.get() && !request.isForMainFrame && isAdHost(request.url.host))
                                WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                            else null

                        // Niente salti verso altre app o negozi.
                        override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest) =
                            request.url.scheme != "https" && request.url.scheme != "http"

                        override fun doUpdateVisitedHistory(v: WebView, newUrl: String, isReload: Boolean) {
                            runCatching { URI(newUrl).host }.getOrNull()?.let { host = it }
                        }
                    }
                    loadUrl(url)
                    view = this
                }
            },
            onRelease = { it.destroy() },
        )
    }
}
