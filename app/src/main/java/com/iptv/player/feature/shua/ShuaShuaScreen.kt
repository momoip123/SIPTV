package com.iptv.player.feature.shua

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.SwipeVertical
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.di.AppViewModels
import com.iptv.player.domain.model.Channel
import com.iptv.player.feature.channel.ChannelLogo
import com.iptv.player.feature.channel.ChannelViewModel
import com.iptv.player.feature.player.PlayerViewModel
import com.iptv.player.ui.components.EmptyState
import com.iptv.player.ui.components.IptvPageBackground
import com.iptv.player.ui.components.IptvTopBar
import com.iptv.player.ui.components.glassBorderColor
import com.iptv.player.ui.components.glassSurfaceColor

/**
 * 刷一刷：按当前频道源生成随机队列，上下滑动逐个切换，单个频道不重复，
 * 一轮刷完后重新洗牌（轮与轮交界处也不会连续出现同一个频道）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShuaShuaScreen(
    onPlayFullscreen: (channelId: Long, sourceId: Long?) -> Unit,
    onOpenConfig: () -> Unit,
    channelViewModel: ChannelViewModel = viewModel(factory = AppViewModels.channel),
    playerViewModel: PlayerViewModel = viewModel(factory = AppViewModels.player)
) {
    val channelState by channelViewModel.uiState.collectAsStateWithLifecycle()
    val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val exoPlayer by playerViewModel.exoPlayer.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    val source = channelState.selectedSource
    val feed = remember(channelState.channels, source?.id) {
        ShuaShuaFeed.build(channelState.channels)
    }

    // 离开页面 / App 进入后台时暂停预览，避免和独立播放页同时出声。
    DisposableEffect(lifecycleOwner, playerViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> playerViewModel.onPauseCalled()
                Lifecycle.Event.ON_RESUME -> playerViewModel.exoPlayer.value?.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            playerViewModel.onPauseCalled()
        }
    }

    IptvPageBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            IptvTopBar(
                title = stringResource(R.string.shua_title),
                subtitle = if (source != null) {
                    stringResource(R.string.shua_subtitle, source.name)
                } else {
                    stringResource(R.string.shua_subtitle_no_source)
                }
            )

            if (feed.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = IptvSpacing.contentBottomInset),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        icon = Icons.Filled.SwipeVertical,
                        title = stringResource(R.string.shua_empty_title),
                        description = stringResource(R.string.shua_empty_desc),
                        actionLabel = stringResource(R.string.shua_empty_action),
                        onAction = onOpenConfig
                    )
                }
            } else {
                val pagerState = rememberPagerState(pageCount = { feed.size })
                val page = pagerState.currentPage.coerceIn(feed.indices)
                val channel = feed[page]

                LaunchedEffect(feed, page) {
                    playerViewModel.openChannel(channel.id)
                }
                LaunchedEffect(channel.id, exoPlayer) {
                    if (playerState.channel?.id == channel.id) {
                        exoPlayer?.play()
                    }
                }
                LaunchedEffect(source?.id) {
                    pagerState.scrollToPage(0)
                }

                VerticalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    beyondViewportPageCount = 1,
                    pageContent = { index ->
                        val item = feed[index]
                        ShuaChannelPage(
                            channel = item,
                            isCurrent = index == page,
                            exoPlayer = exoPlayer,
                            isBuffering = playerState.isBuffering,
                            errorMessage = playerState.errorMessage,
                            logoUrl = channelState.localLogos[item.name.lowercase()] ?: item.logoUrl,
                            epgTitle = channelState.epgNow[item.id]?.title,
                            onPlayFullscreen = {
                                playerViewModel.onPauseCalled()
                                onPlayFullscreen(item.id, item.sourceId)
                            }
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun ShuaChannelPage(
    channel: Channel,
    isCurrent: Boolean,
    exoPlayer: ExoPlayer?,
    isBuffering: Boolean,
    errorMessage: String?,
    logoUrl: String?,
    epgTitle: String?,
    onPlayFullscreen: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = IptvSpacing.screenHorizontal)
            .padding(top = 8.dp, bottom = IptvSpacing.contentBottomInset),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(IptvRadius.lg))
                .background(Color(0xFF050607))
                .border(1.dp, glassBorderColor(), RoundedCornerShape(IptvRadius.lg))
        ) {
            ShuaPoster(channel = channel, logoUrl = logoUrl)
            if (isCurrent && exoPlayer != null) {
                PlayerPreview(exoPlayer = exoPlayer)
            }
            if (isCurrent && (exoPlayer == null || isBuffering)) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(28.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(IptvRadius.pill))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF5F57))
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = stringResource(R.string.shua_live),
                    color = Color.White.copy(alpha = 0.90f),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            if (!channel.groupName.isNullOrBlank()) {
                Text(
                    text = channel.groupName.orEmpty(),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(IptvRadius.pill))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    maxLines = 1
                )
            }

            if (isCurrent && errorMessage != null) {
                Text(
                    text = stringResource(R.string.shua_play_error),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(IptvRadius.button))
                .background(Color.White)
                .clickable(onClick = onPlayFullscreen)
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Fullscreen,
                contentDescription = null,
                tint = Color(0xFF07090E),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.shua_fullscreen),
                color = Color(0xFF07090E),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = channel.name,
            modifier = Modifier.fillMaxWidth(),
            color = Color.White,
            fontSize = 21.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = epgTitle?.let { stringResource(R.string.shua_now_playing, it) }
                ?: stringResource(R.string.shua_no_program),
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.SwipeVertical,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.42f),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.shua_swipe_hint),
                color = Color.White.copy(alpha = 0.42f),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun ShuaPoster(channel: Channel, logoUrl: String?) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF20242C), Color(0xFF0C0E13))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!logoUrl.isNullOrBlank()) {
            ChannelLogo(logoUrl = logoUrl, name = channel.name, size = 92.dp)
        } else {
            Text(
                text = channel.name.take(2),
                color = Color.White.copy(alpha = 0.56f),
                fontSize = 32.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun PlayerPreview(exoPlayer: ExoPlayer) {
    AndroidView(
        factory = { context ->
            PlayerView(context).apply {
                useController = false
                setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                setBackgroundColor(android.graphics.Color.BLACK)
                keepScreenOn = true
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                player = exoPlayer
            }
        },
        update = { view ->
            if (view.player !== exoPlayer) view.player = exoPlayer
            view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        },
        modifier = Modifier.fillMaxSize()
    )
}
