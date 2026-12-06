package com.iptv.player.feature.web

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.ui.components.AutoFitText
import com.iptv.player.ui.components.iptvPageGradient
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import org.json.JSONObject

/** 网页播放页的状态：接管中、播放中、没能自动播、系统 WebView 不可用 */
private enum class WebPlayState { Loading, Playing, Failed, Unavailable }

/**
 * 网页频道播放页：WebView 加载 H5 直播页，注入脚本把画面铺满全屏并自动起播。
 *
 * WebView 的创建、配置、脚本注入全部做了防御：任何一步失败都只是显示提示页，
 * 不会把进程带崩。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebPlayerScreen(
    url: String,
    title: String,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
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
    // 用普通数组持有 WebView：factory 阶段不能直接写 Compose 状态，否则会在组合期改快照
    val webViewRef = remember { arrayOfNulls<WebView>(1) }
    var webViewReady by remember { mutableStateOf(false) }

    LaunchedEffect(webViewReady, reloadToken) {
        val webView = webViewRef[0] ?: return@LaunchedEffect
        state = WebPlayState.Loading
        errorCode = null
        refreshing = false
        runCatching { webView.loadUrl(url) }.onFailure {
            state = WebPlayState.Failed
            errorCode = "load-failed"
        }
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
            val webView = webViewRef[0] ?: return@onDispose
            runCatching {
                (webView.parent as? android.view.ViewGroup)?.removeView(webView)
            }
            runCatching { webView.stopLoading() }
            runCatching { webView.loadUrl("about:blank") }
            runCatching { webView.removeJavascriptInterface("SiptvBridge") }
            runCatching { webView.destroy() }
            webViewRef[0] = null
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .iptvPageGradient()
    ) {
        // 竖屏和普通播放页一个样子：顶部标题栏 + 16:9 画面，不再强制横屏铺满
        val portrait = maxWidth < maxHeight

        if (portrait) {
            WebPortraitTopBar(
                title = title,
                onBack = onBack,
                onToggleFullscreen = onToggleFullscreen,
                onReload = { reloadToken += 1 },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
            )
        }

        // 画面容器：竖屏是 16:9 卡片，横屏铺满。modifier 变化不会重建 WebView
        Box(
            modifier = if (portrait) {
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(
                        top = 56.dp,
                        start = IptvSpacing.screenHorizontal,
                        end = IptvSpacing.screenHorizontal
                    )
                    .aspectRatio(16f / 9f)
            } else {
                Modifier.fillMaxSize()
            }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    // 系统 WebView 缺失/被禁用时这里会抛异常，直接给提示页，不进死循环
                    val created = runCatching {
                        WebView(ctx).apply {
                            runCatching { setBackgroundColor(AndroidColor.BLACK) }
                            runCatching { configureWebSettings(settings) }
                            runCatching {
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
                                                    "refreshing" -> refreshing = true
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
                            }
                            runCatching {
                                webViewClient = object : WebViewClient() {
                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        runCatching { view?.injectPlayerScripts() }
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: android.webkit.WebResourceRequest?,
                                        error: android.webkit.WebResourceError?
                                    ) {
                                        super.onReceivedError(view, request, error)
                                        // 只处理主文档失败，子资源失败交给脚本自愈
                                        if (request?.isForMainFrame != true) return
                                        mainHandler.post {
                                            if (everPlayed) return@post
                                            state = WebPlayState.Failed
                                            errorCode = "load-failed"
                                        }
                                    }
                                }
                            }
                        }
                    }.getOrNull()

                    if (created == null) {
                        webViewRef[0] = null
                        // 组合期不能直接改状态，推到下一帧
                        mainHandler.post { state = WebPlayState.Unavailable }
                        View(ctx)
                    } else {
                        webViewRef[0] = created
                        mainHandler.post { webViewReady = true }
                        created
                    }
                }
            )

                AnimatedVisibility(
                    visible = refreshing && state != WebPlayState.Failed,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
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

                if (state == WebPlayState.Failed || state == WebPlayState.Unavailable) {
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
                                text = stringResource(
                                    if (state == WebPlayState.Unavailable) {
                                        R.string.web_player_unavailable
                                    } else {
                                        R.string.web_player_failed
                                    }
                                ),
                                color = Color(0xB3FFFFFF),
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(
                                    if (state == WebPlayState.Unavailable) {
                                        R.string.web_player_unavailable_hint
                                    } else {
                                        reasonRes(errorCode)
                                    }
                                ),
                                color = Color(0x80FFFFFF),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                            Row(
                                modifier = Modifier.padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (state != WebPlayState.Unavailable) {
                                    PillButton(
                                        label = stringResource(R.string.web_player_retry),
                                        filled = true,
                                        onClick = { reloadToken += 1 }
                                    )
                                }
                                PillButton(
                                    label = stringResource(R.string.web_player_back),
                                    filled = state == WebPlayState.Unavailable,
                                    onClick = onBack
                                )
                            }
                        }
                    }
                }
            }
        }

        // 横屏/全屏时保留悬浮按钮，竖屏用顶部标题栏里的按钮
        if (!portrait) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassRoundButton(icon = Icons.Rounded.ArrowBack, onClick = onBack)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassRoundButton(
                        icon = if (isFullscreen) Icons.Rounded.FullscreenExit
                        else Icons.Rounded.Fullscreen,
                        onClick = onToggleFullscreen
                    )
                    GlassRoundButton(
                        icon = Icons.Rounded.Refresh,
                        onClick = { reloadToken += 1 }
                    )
                }
            }
        }
    }
}

/** 竖屏顶部栏：与普通播放页一致——左返回、中标题、右全屏/刷新 */
@Composable
private fun WebPortraitTopBar(
    title: String,
    onBack: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onReload: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.height(56.dp),
        contentAlignment = Alignment.Center
    ) {
        AutoFitText(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            modifier = Modifier
                .padding(horizontal = 64.dp)
                .align(Alignment.Center)
        )
        IconButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            Icon(
                imageVector = Icons.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.web_player_back),
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleFullscreen) {
                Icon(
                    imageVector = Icons.Rounded.Fullscreen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            IconButton(onClick = onReload) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

private fun reasonRes(code: String?): Int = when (code) {
    "iframe" -> R.string.web_player_error_iframe
    "no-video" -> R.string.web_player_error_no_video
    "load-failed" -> R.string.web_player_error_load
    else -> R.string.web_player_error_timeout
}

/** WebView 设置逐项兜底：不同 ROM 的 WebView 实现差异较大，单项失败不能影响整体 */
private fun configureWebSettings(settings: WebSettings) {
    runCatching {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        // 直播页自己要起播，不能等用户手势
        settings.mediaPlaybackRequiresUserGesture = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.userAgentString = settings.userAgentString.replace("; wv", "")
    }
}

/**
 * 注入 hls.js 与接管脚本。
 *
 * hls.js 约 290KB，一次性 evaluateJavascript 在部分机型上会失败，因此分块塞进
 * 页面缓存再用 eval 拼接执行；页面若禁用 eval，接管脚本会退化为页面自带播放器。
 */
private fun WebView.injectPlayerScripts() {
    val assets = context.assets
    runCatching {
        val hls = assets.open("web/hls.light.min.js").bufferedReader().use { it.readText() }
        evalInChunks(hls)
    }
    runCatching {
        val bridge = assets.open("web/web_player.js").bufferedReader().use { it.readText() }
        evaluateJavascript(bridge, null)
    }
}

private fun WebView.evalInChunks(script: String, chunkSize: Int = 24_000) {
    if (script.length <= chunkSize) {
        evaluateJavascript(script, null)
        return
    }
    evaluateJavascript("window.__siptvChunks=[];", null)
    var index = 0
    while (index < script.length) {
        val end = minOf(index + chunkSize, script.length)
        val part = script.substring(index, end)
        evaluateJavascript("window.__siptvChunks.push(${JSONObject.quote(part)});", null)
        index = end
    }
    evaluateJavascript(
        "(function(){var p=window.__siptvChunks||[];window.__siptvChunks=null;(0,eval)(p.join(''));})();",
        null
    )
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
