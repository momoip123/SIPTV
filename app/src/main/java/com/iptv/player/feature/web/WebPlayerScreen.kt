package com.iptv.player.feature.web

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.iptv.player.R
import kotlinx.coroutines.delay

/** 网页播放页的三种状态：接管中、播放中、没能自动播 */
private enum class WebPlayState { Loading, Playing, Failed }

/**
 * 网页频道播放页：WebView 加载 H5 直播页，注入脚本把画面铺满全屏并自动起播。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebPlayerScreen(
    url: String,
    title: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(WebPlayState.Loading) }
    var errorCode by remember { mutableStateOf<String?>(null) }
    var reloadToken by remember { mutableIntStateOf(0) }
    // 自动重新取流时的轻提示：已出过画面的情况下不遮画面，只在顶部提示
    var refreshing by remember { mutableStateOf(false) }
    var everPlayed by remember { mutableStateOf(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val webView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(AndroidColor.BLACK)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                // 直播页自己要起播，不能等用户手势
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                cacheMode = WebSettings.LOAD_DEFAULT
                useWideViewPort = true
                loadWithOverviewMode = true
                // 部分站点会拒绝带 wv 标记的 UA
                userAgentString = userAgentString.replace("; wv", "")
            }
            addJavascriptInterface(
                object {
                    @JavascriptInterface
                    fun onState(code: String, detail: String) {
                        mainHandler.post {
                            when (code) {
                                "playing" -> {
                                    everPlayed = true
                                    refreshing = false
                                    state = WebPlayState.Playing
                                    errorCode = null
                                }
                                "refreshing" -> {
                                    refreshing = true
                                }
                                "error" -> {
                                    refreshing = false
                                    state = WebPlayState.Failed
                                    errorCode = detail
                                }
                            }
                        }
                    }
                },
                "SiptvBridge"
            )
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    view?.injectWebPlayer()
                }
            }
        }
    }

    LaunchedEffect(reloadToken) {
        state = WebPlayState.Loading
        errorCode = null
        refreshing = false
        webView.loadUrl(url)
        // 16 秒还没出过画面就认为这个页面接管失败，别一直转圈；
        // 已经播过的交给注入脚本自愈，不再打断观看
        delay(16_000)
        if (!everPlayed && state != WebPlayState.Playing) {
            state = WebPlayState.Failed
            if (errorCode == null) errorCode = "timeout"
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.destroy()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            GlassRoundButton(icon = Icons.Rounded.ArrowBack, onClick = onBack)
            GlassRoundButton(
                icon = Icons.Rounded.Refresh,
                onClick = { reloadToken += 1 }
            )
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = refreshing,
            enter = androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xCC000000))
                    .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 1.5.dp,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = stringResource(R.string.web_player_refreshing),
                    color = Color(0xE6FFFFFF),
                    fontSize = 12.sp
                )
            }
        }

        if (state == WebPlayState.Loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xA6000000)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = stringResource(R.string.web_player_loading),
                        color = Color(0xE6FFFFFF),
                        fontSize = 13.sp
                    )
                }
            }
        }

        if (state == WebPlayState.Failed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF2000000)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 340.dp)
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (title.isNotBlank()) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                    Text(
                        text = stringResource(R.string.web_player_failed),
                        color = Color(0xB3FFFFFF),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(reasonRes(errorCode)),
                        color = Color(0x80FFFFFF),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PillButton(
                            label = stringResource(R.string.web_player_retry),
                            filled = true,
                            onClick = { reloadToken += 1 }
                        )
                        PillButton(
                            label = stringResource(R.string.web_player_back),
                            filled = false,
                            onClick = onBack
                        )
                    }
                }
            }
        }
    }
}

private fun reasonRes(code: String?): Int = when (code) {
    "iframe" -> R.string.web_player_error_iframe
    "no-video" -> R.string.web_player_error_no_video
    else -> R.string.web_player_error_timeout
}

/** 把 hls.js 与接管脚本注入当前页面；脚本自带幂等保护，重复注入无副作用 */
private fun WebView.injectWebPlayer() {
    val assets = context.assets
    val hls = runCatching {
        assets.open("web/hls.light.min.js").bufferedReader().use { it.readText() }
    }.getOrNull()
    val bridge = runCatching {
        assets.open("web/web_player.js").bufferedReader().use { it.readText() }
    }.getOrNull()
    if (hls != null) evaluateJavascript(hls, null)
    if (bridge != null) evaluateJavascript(bridge, null)
}

@Composable
private fun GlassRoundButton(icon: ImageVector, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color(0x73000000))
            .border(1.dp, Color(0x33FFFFFF), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xF2FFFFFF),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun PillButton(label: String, filled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (filled) Color(0xF2FFFFFF) else Color(0x1FFFFFFF))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            color = if (filled) Color(0xFF16171B) else Color(0xF2FFFFFF),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
