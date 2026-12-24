package com.monorig.app.ui.components

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.monorig.app.data.jd.JdScraperController
import com.monorig.app.ui.theme.LocalMonoPalette

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun JdWebViewHost(
    controller: JdScraperController,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val overlay by controller.overlayState.collectAsState()
    val p = LocalMonoPalette.current

    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            settings.userAgentString = JdScraperController.MOBILE_USER_AGENT
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {}
            webChromeClient = WebChromeClient()
        }
    }

    DisposableEffect(webView) {
        controller.attachWebView(webView)
        onDispose {
            controller.detachWebView(webView)
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
    }

    val containerModifier = if (overlay.visible) {
        modifier
            .fillMaxSize()
            .background(p.bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    } else {
        modifier
            .size(1.dp)
            .alpha(0f)
    }

    Column(modifier = containerModifier) {
        if (overlay.visible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = overlay.title.ifBlank { "京东验证" },
                    color = p.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!overlay.isLoginOnly) {
                        Box(
                            modifier = Modifier
                                .background(p.inverseBg, RoundedCornerShape(6.dp))
                                .clickable { controller.continueAfterVerification() }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("继续抓取", color = p.inverseText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .border(1.dp, p.border, RoundedCornerShape(6.dp))
                            .clickable { controller.cancelOverlay() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(if (overlay.isLoginOnly) "完成" else "取消", color = p.textPrimary, fontSize = 12.sp)
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = p.border)
        }

        // Single stable AndroidView instance to prevent ViewGroup reparenting crashes
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize()
        )
    }
}
