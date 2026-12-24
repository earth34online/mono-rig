package com.monorig.app.data.jd

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebView
import com.monorig.app.domain.model.RawJdCandidate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URLEncoder

@Serializable
private data class JsSearchPayload(
    val status: String = "LOADING",
    val reason: String = "",
    val url: String = "",
    val items: List<RawJdCandidate> = emptyList()
)

@Serializable
private data class JsDetailPayload(
    val status: String = "LOADING",
    val reason: String = "",
    val title: String = "",
    val priceCents: Long = 0L,
    val imageUrl: String = "",
    val shopName: String = "",
    val isSelfOperated: Boolean = false,
    val goodRatePercent: Double? = null,
    val commentCount: Int? = null,
    val url: String = ""
)

data class JdDetailSnapshot(
    val title: String,
    val priceCents: Long,
    val imageUrl: String,
    val shopName: String,
    val isSelfOperated: Boolean,
    val goodRatePercent: Double?,
    val commentCount: Int?
)

data class WebViewOverlayState(
    val visible: Boolean = false,
    val title: String = "",
    val isLoginOnly: Boolean = false
)

sealed interface JdSearchResult {
    data class Success(val candidates: List<RawJdCandidate>) : JdSearchResult
    data class Error(val message: String) : JdSearchResult
}

class JdScraperController(private val parserScript: String) {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    @Volatile
    private var webView: WebView? = null

    private var verificationSignal: CompletableDeferred<Boolean>? = null

    private val _overlayState = MutableStateFlow(WebViewOverlayState())
    val overlayState: StateFlow<WebViewOverlayState> = _overlayState.asStateFlow()

    fun attachWebView(view: WebView) {
        webView = view
    }

    fun detachWebView(view: WebView) {
        if (webView === view) {
            webView = null
        }
    }

    fun openJdLoginOverlay() {
        val wv = webView ?: return
        _overlayState.value = WebViewOverlayState(visible = true, title = "京东登录", isLoginOnly = true)
        wv.post {
            wv.loadUrl("https://plogin.m.jd.com/login/login")
        }
    }

    fun clearJdCookies() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
    }

    fun continueAfterVerification() {
        _overlayState.value = WebViewOverlayState(visible = false)
        verificationSignal?.complete(true)
    }

    fun cancelOverlay() {
        _overlayState.value = WebViewOverlayState(visible = false)
        verificationSignal?.complete(false)
    }

    suspend fun search(keyword: String): JdSearchResult = mutex.withLock {
        val wv = webView ?: return JdSearchResult.Error("内置抓取组件未就绪")
        val encoded = withContext(Dispatchers.IO) { URLEncoder.encode(keyword.trim(), "UTF-8") }
        val url = "https://so.m.jd.com/ware/search.action?keyword=$encoded"

        withContext(Dispatchers.Main) {
            wv.loadUrl(url)
        }

        var rounds = 0
        while (rounds < 20) {
            delay(if (rounds == 0) 1400L else 650L)
            val raw = evalJs(wv, "$parserScript; window.__monoRigParseSearch();")
            val payload = decodePayload<JsSearchPayload>(raw)

            when (payload?.status) {
                "OK" -> {
                    if (payload.items.isNotEmpty()) {
                        CookieManager.getInstance().flush()
                        return JdSearchResult.Success(payload.items)
                    }
                }
                "NEEDS_VERIFICATION" -> {
                    val resumed = awaitUserVerification(payload.reason.ifBlank { "京东安全验证" })
                    if (!resumed) return JdSearchResult.Error("已取消京东验证")
                    withContext(Dispatchers.Main) {
                        val current = wv.url.orEmpty()
                        if (!current.contains("search.action")) {
                            wv.loadUrl(url)
                        }
                    }
                    rounds = 0
                    continue
                }
            }
            rounds++
        }
        return JdSearchResult.Error("未提取到京东商品，可点右上角登录京东后重试")
    }

    suspend fun fetchItemDetail(skuId: String): JdDetailSnapshot? = mutex.withLock {
        val wv = webView ?: return null
        val url = "https://item.m.jd.com/product/$skuId.html"
        withContext(Dispatchers.Main) {
            wv.loadUrl(url)
        }

        var rounds = 0
        while (rounds < 16) {
            delay(if (rounds == 0) 1300L else 650L)
            val raw = evalJs(wv, "$parserScript; window.__monoRigParseDetail();")
            val payload = decodePayload<JsDetailPayload>(raw)
            when (payload?.status) {
                "OK" -> {
                    if (payload.priceCents > 0L) {
                        return JdDetailSnapshot(
                            title = payload.title,
                            priceCents = payload.priceCents,
                            imageUrl = payload.imageUrl,
                            shopName = payload.shopName,
                            isSelfOperated = payload.isSelfOperated,
                            goodRatePercent = payload.goodRatePercent,
                            commentCount = payload.commentCount
                        )
                    }
                }
                "NEEDS_VERIFICATION" -> {
                    val resumed = awaitUserVerification("京东验证")
                    if (!resumed) return null
                    withContext(Dispatchers.Main) {
                        wv.loadUrl(url)
                    }
                    rounds = 0
                    continue
                }
            }
            rounds++
        }
        return null
    }

    private suspend fun awaitUserVerification(title: String): Boolean {
        val deferred = CompletableDeferred<Boolean>()
        verificationSignal = deferred
        _overlayState.value = WebViewOverlayState(visible = true, title = title, isLoginOnly = false)
        return try {
            deferred.await()
        } finally {
            verificationSignal = null
        }
    }

    private suspend fun evalJs(wv: WebView, script: String): String? = withContext(Dispatchers.Main) {
        val result = CompletableDeferred<String?>()
        wv.evaluateJavascript(script) { value ->
            result.complete(value)
        }
        result.await()
    }

    private inline fun <reified T> decodePayload(evalResult: String?): T? {
        if (evalResult.isNullOrBlank() || evalResult == "null") return null
        return runCatching {
            val unescaped = json.decodeFromString<String>(evalResult)
            json.decodeFromString<T>(unescaped)
        }.getOrNull()
    }

    companion object {
        const val MOBILE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        fun openProductInJd(context: Context, skuId: String?, fallbackUrl: String?) {
            val cleanSku = skuId?.takeIf { it.all(Char::isDigit) && it.length >= 6 }
            if (cleanSku != null) {
                val appUri = Uri.parse(
                    "openapp.jdmobile://virtual?params=" +
                        URLEncoder.encode(
                            """{"category":"jump","des":"productDetail","skuId":"$cleanSku","sourceType":"JSHOP_SOURCE_TYPE","sourceValue":"JSHOP_SOURCE_VALUE"}""",
                            "UTF-8"
                        )
                )
                val appIntent = Intent(Intent.ACTION_VIEW, appUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (runCatching { context.startActivity(appIntent) }.isSuccess) return
            }
            val webUrl = fallbackUrl?.takeIf { it.startsWith("http") }
                ?: cleanSku?.let { "https://item.m.jd.com/product/$it.html" }
                ?: return
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(webIntent) }
        }
    }
}
