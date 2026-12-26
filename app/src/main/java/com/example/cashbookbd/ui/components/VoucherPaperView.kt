package com.example.cashbookbd.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.cashbookbd.R
import com.example.cashbookbd.core.ServerConfig
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * A voucher drawn as the web draws its paper: the branch's saved Paper Layout,
 * or the default one -- the owner's rule (2026-12-24) that the popup look like
 * the Paper Layout module. On screen only; nothing here prints.
 *
 * The paper is the web's own code (DocumentPrint and the print components
 * VoucherPrintRegistry uses), packed into assets/paper/ by the web repo's
 * `vite.paper.config.ts`. [kind] names the print component, [dataJson] is the
 * endpoint's payload exactly as the web hands it over, [settingsJson] the
 * get-settings payload the letterhead and footer read.
 *
 * ⚠️ THE PAGE IS SERVED UNDER THE API'S OWN ORIGIN. The papers build the
 * letterhead logo's address from window.location.origin, as the one-install
 * web build does, so the page is loaded at `<api origin>/__app_paper__/...`
 * and those few paths -- plus the Bangla font the stylesheet names -- are
 * answered from the app's assets. Every other request (the logo itself) goes
 * to the server as usual. Links never navigate: the page is a picture.
 *
 * [onFailed] fires if the page cannot draw the paper, so the caller can fall
 * back to its own view.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VoucherPaperView(
    kind: String,
    dataJson: String,
    settingsJson: String,
    language: String,
    modifier: Modifier = Modifier,
    onRendered: () -> Unit = {},
    onFailed: (String) -> Unit = {},
) {
    val renderedNow by rememberUpdatedState(onRendered)
    val failedNow by rememberUpdatedState(onFailed)
    val origin = remember { paperOrigin() }
    var webView by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose { webView?.destroy() }
    }

    Box(modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                val main = Handler(Looper.getMainLooper())
                WebView(context).apply {
                    webView = this
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.setSupportZoom(true)
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun rendered() {
                                main.post { renderedNow() }
                            }

                            @JavascriptInterface
                            fun failed(message: String) {
                                main.post { failedNow(message) }
                            }
                        },
                        "CashbookPaperHost",
                    )
                    webViewClient = PaperClient(context, origin) { view ->
                        // render() returns nothing, so it must not sit left of an ||:
                        // that reported every drawn paper as failed.
                        val call = "window.CashbookPaper ? window.CashbookPaper.render({kind:" +
                            jsString(kind) + ",language:" + jsString(language) +
                            ",data:" + dataJson.ifBlank { "null" } +
                            ",settings:" + settingsJson.ifBlank { "null" } + "})" +
                            " : CashbookPaperHost.failed('paper bundle missing')"
                        view.evaluateJavascript(call, null)
                    }
                    loadUrl("$origin$PAPER_PATH/paper.html")
                }
            },
        )
    }
}

private const val PAPER_PATH = "/__app_paper__"

/** scheme://host[:port] of the server the user is signed in to. */
private fun paperOrigin(): String {
    val url = ServerConfig.currentBaseUrl.toHttpUrlOrNull() ?: return "https://localhost"
    val port = if (url.port == okhttp3.HttpUrl.defaultPort(url.scheme)) "" else ":${url.port}"
    return "${url.scheme}://${url.host}$port"
}

private fun jsString(value: String): String = com.google.gson.Gson().toJson(value)

private class PaperClient(
    private val context: Context,
    private val origin: String,
    private val onLoaded: (WebView) -> Unit,
) : WebViewClient() {

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true

    override fun onPageFinished(view: WebView, url: String?) {
        if (url?.startsWith(origin + PAPER_PATH) == true) onLoaded(view)
    }

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        val url = request.url
        if (!url.toString().startsWith(origin)) return null
        val path = url.path.orEmpty()
        return when {
            path.startsWith("$PAPER_PATH/") -> asset("paper/" + path.removePrefix("$PAPER_PATH/"))
            // The stylesheet's Bangla face: the app already carries it.
            path == "/fonts/NikoshBAN.ttf" -> runCatching {
                WebResourceResponse("font/ttf", null, context.resources.openRawResource(R.font.nikosh_ban))
            }.getOrNull()
            else -> null
        }
    }

    private fun asset(name: String): WebResourceResponse? {
        if (name.contains("..")) return null
        val mime = when (name.substringAfterLast('.')) {
            "html" -> "text/html"
            "js" -> "application/javascript"
            "css" -> "text/css"
            else -> "application/octet-stream"
        }
        return runCatching { WebResourceResponse(mime, "utf-8", context.assets.open(name)) }.getOrNull()
    }
}

/**
 * A closable popup holding one web paper -- for a screen's own document (the
 * hotel bill, a quotation, an installment statement) rather than a voucher
 * number. [kind] and [dataJson] are as [VoucherPaperView] takes them; the
 * branch settings the letterhead reads are fetched here. Nothing prints.
 */
@Composable
fun PaperDialog(
    title: String,
    kind: String,
    dataJson: String,
    onDismiss: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repository = remember {
        com.example.cashbookbd.data.repository.VoucherViewRepository(
            com.example.cashbookbd.di.ServiceLocator.provideWebApi(context),
        )
    }
    var settingsJson by remember { mutableStateOf<String?>(null) }
    var drawn by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val language = remember {
        com.example.cashbookbd.core.LanguagePreference.get(context).tag
            .ifBlank { java.util.Locale.getDefault().language }
    }
    val height = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.68f)
    androidx.compose.runtime.LaunchedEffect(Unit) { settingsJson = repository.paperSettings() }

    AppDialogFrame(
        title = title,
        onDismiss = onDismiss,
        confirmButton = {
            PrimaryButton(androidx.compose.ui.res.stringResource(R.string.common_close), onClick = onDismiss)
        },
    ) {
        val box = Modifier.fillMaxWidth().height(height.dp)
        when {
            problem != null -> FormMessage(problem, isError = true)
            settingsJson == null -> LoadingState(box)
            else -> Box(box) {
                VoucherPaperView(
                    kind = kind,
                    dataJson = dataJson,
                    settingsJson = settingsJson!!,
                    language = language,
                    modifier = box,
                    onRendered = { drawn = true },
                    onFailed = { problem = it },
                )
                if (!drawn) LoadingState(Modifier.fillMaxSize())
            }
        }
    }
}

