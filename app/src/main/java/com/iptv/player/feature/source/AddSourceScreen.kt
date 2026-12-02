package com.iptv.player.feature.source

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.BrandBlue
import com.iptv.player.core.designsystem.theme.BrandBlueDeep
import com.iptv.player.core.designsystem.theme.BrandBlueSoft
import com.iptv.player.core.designsystem.theme.BrandBlueStart
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.di.AppViewModels
import com.iptv.player.ui.components.IptvCard
import com.iptv.player.ui.components.cardShadow
import com.iptv.player.ui.components.IptvTopBar
import com.iptv.player.ui.components.glassBorderColor
import com.iptv.player.ui.components.glassSurfaceColor
import com.iptv.player.ui.components.elevatedCardColor
import com.iptv.player.ui.components.iptvPageGradient
import com.iptv.player.ui.components.NetworkTestRow
import com.iptv.player.ui.components.InfoPill
import com.iptv.player.ui.components.PrimaryButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AddSourceScreen(
    onSaved: () -> Unit,
    viewModel: AddSourceViewModel = viewModel(factory = AppViewModels.addSource)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.onFileSelected(uri)
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    // 粘贴文本是否处于「占满全屏」的放大编辑态
    var textExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                is AddSourceEvent.Parsed -> context.getString(
                    R.string.add_parse_result, event.channels, event.groups
                )
                is AddSourceEvent.ParseFailed -> context.getString(
                    R.string.add_parse_failed, event.reason
                )
                is AddSourceEvent.Saved -> context.getString(
                    R.string.add_saved, event.name, event.channels
                )
                is AddSourceEvent.Duplicate -> context.getString(R.string.add_error_duplicate)
                is AddSourceEvent.Failure -> context.getString(
                    R.string.add_parse_failed, event.reason
                )
                AddSourceEvent.NeedName -> context.getString(R.string.add_error_empty_name)
                AddSourceEvent.NoFile -> context.getString(R.string.add_error_no_file)
                AddSourceEvent.EmptyInput -> context.getString(R.string.add_error_empty_content)
                AddSourceEvent.InvalidUrl -> context.getString(R.string.add_error_invalid_url)
                AddSourceEvent.NeedParseFirst -> context.getString(R.string.add_parse_first)
                is AddSourceEvent.ReadFileFailed -> context.getString(
                    R.string.add_error_read_file, event.reason
                )
            }
            // 提示不阻塞流程：保存成功后立刻返回，避免页面卡在"已保存"状态
            scope.launch { snackbarHostState.showSnackbar(message) }
            if (event is AddSourceEvent.Saved) {
                viewModel.reset()
                onSaved()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .iptvPageGradient()
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxHeight()
                .widthIn(max = 800.dp)
                .verticalScroll(rememberScrollState())
        ) {
            IptvTopBar(
                title = stringResource(R.string.add_title),
                subtitle = stringResource(R.string.add_desc)
            )

            ImportTabRow(
                selected = state.tab,
                onSelect = viewModel::onTabChange,
                modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)
            )

            Spacer(modifier = Modifier.height(IptvSpacing.lg))

            when (state.tab) {
                ImportTab.FILE -> FileTab(
                    state = state,
                    onPick = {
                        filePicker.launch(
                            arrayOf(
                                "audio/x-mpegurl",
                                "application/vnd.apple.mpegurl",
                                "application/octet-stream",
                                "text/plain",
                                "*/*"
                            )
                        )
                    },
                    onNameChange = viewModel::onNameChange
                )

                ImportTab.TEXT -> TextTab(
                    state = state,
                    onNameChange = viewModel::onNameChange,
                    onContentChange = viewModel::onContentChange,
                    onExpand = { textExpanded = true }
                )

                ImportTab.URL -> UrlTab(
                    state = state,
                    onNameChange = viewModel::onNameChange,
                    onUrlChange = viewModel::onUrlChange
                )
            }

            Spacer(modifier = Modifier.height(IptvSpacing.md))
            UserAgentField(
                value = state.userAgent,
                onValueChange = viewModel::onUserAgentChange,
                modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)
            )

            Spacer(modifier = Modifier.height(IptvSpacing.lg))

            if (state.previewChannels != null) {
                IptvCard(
                    modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)
                ) {
                    Row(
                        modifier = Modifier.padding(IptvSpacing.lg),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.size(IptvSpacing.md))
                        Text(
                            text = stringResource(
                                R.string.add_parse_result,
                                state.previewChannels ?: 0,
                                state.previewGroups ?: 0
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            HintBar(
                text = stringResource(R.string.add_hint),
                modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal, vertical = 14.dp)
            )

            Column(modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)) {
                if (state.tab != ImportTab.FILE) {
                    SecondaryAction(
                        text = stringResource(R.string.add_parse),
                        enabled = !state.isParsing && !state.isSaving,
                        onClick = viewModel::parse,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(IptvSpacing.md))
                }
                PrimaryButton(
                    text = stringResource(R.string.add_save),
                    onClick = viewModel::save,
                    enabled = !state.isSaving && !state.isParsing
                )
            }

            if (state.isParsing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = IptvSpacing.md),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.size(IptvSpacing.sm))
                    Text(
                        text = stringResource(R.string.loading),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(IptvSpacing.contentBottomInset))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(IptvSpacing.lg)
        )
    }

    if (textExpanded) {
        TextEditorOverlay(
            value = state.content,
            onValueChange = viewModel::onContentChange,
            onCollapse = { textExpanded = false },
            onParse = {
                textExpanded = false
                viewModel.parse()
            }
        )
    }
}

/**
 * 粘贴文本的放大编辑浮层：铺满整个屏幕（保留状态栏，不做沉浸式全屏），
 * 点右上角「缩小」回到常规页面，文本内容与 ViewModel 双向同步，不会丢失。
 */
@Composable
private fun TextEditorOverlay(
    value: String,
    onValueChange: (String) -> Unit,
    onCollapse: () -> Unit,
    onParse: () -> Unit
) {
    Dialog(
        onDismissRequest = onCollapse,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true
        )
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = IptvSpacing.screenHorizontal, vertical = IptvSpacing.md)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.add_text_editor_title),
                        style = IptvText.body15.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onCollapse) {
                        Icon(
                            imageVector = Icons.Filled.FullscreenExit,
                            contentDescription = stringResource(R.string.add_text_collapse),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = IptvSpacing.sm),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.add_text_input_hint),
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    shape = RoundedCornerShape(IptvRadius.cardTight),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = BrandBlue,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = IptvSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(IptvSpacing.md)
                ) {
                    SecondaryAction(
                        text = stringResource(R.string.add_text_collapse),
                        enabled = true,
                        onClick = onCollapse,
                        modifier = Modifier.weight(1f)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        PrimaryButton(
                            text = stringResource(R.string.add_parse),
                            onClick = onParse,
                            enabled = true
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportTabRow(
    selected: ImportTab,
    onSelect: (ImportTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .cardShadow(shape)
            .clip(shape)
            .background(elevatedCardColor())
            .border(1.dp, glassBorderColor().copy(alpha = 0.35f), shape)
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ImportTabItem(
            label = stringResource(R.string.add_tab_file),
            selected = selected == ImportTab.FILE,
            onClick = { onSelect(ImportTab.FILE) },
            modifier = Modifier.weight(1f)
        )
        ImportTabItem(
            label = stringResource(R.string.add_tab_text),
            selected = selected == ImportTab.TEXT,
            onClick = { onSelect(ImportTab.TEXT) },
            modifier = Modifier.weight(1f)
        )
        ImportTabItem(
            label = stringResource(R.string.add_tab_url),
            selected = selected == ImportTab.URL,
            onClick = { onSelect(ImportTab.URL) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ImportTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else Color.Transparent
            )
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = IptvText.body15.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/** 小标题在上、输入框在下的字段块 */
@Composable
private fun FieldBlock(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = IptvText.caption.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun NameField(value: String, onNameChange: (String) -> Unit) {
    FieldBlock(title = stringResource(R.string.add_source_name)) {
        OutlinedTextField(
            value = value,
            onValueChange = onNameChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            placeholder = {
                Text(
                    text = stringResource(R.string.add_source_name_hint),
                    style = IptvText.body15,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(IptvRadius.cardTight),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = glassSurfaceColor(),
                unfocusedContainerColor = glassSurfaceColor(),
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                unfocusedBorderColor = glassBorderColor()
            )
        )
    }
}

@Composable
private fun UserAgentField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    FieldBlock(title = "User-Agent", modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            placeholder = {
                Text(
                    text = stringResource(R.string.add_user_agent_hint),
                    style = IptvText.body15,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(IptvRadius.cardTight),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = glassSurfaceColor(),
                unfocusedContainerColor = glassSurfaceColor(),
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                unfocusedBorderColor = glassBorderColor()
            )
        )
    }
}

@Composable
private fun FileTab(
    state: AddSourceUiState,
    onPick: () -> Unit,
    onNameChange: (String) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(IptvRadius.lg))
                .background(glassSurfaceColor())
                .dashedBorder(MaterialTheme.colorScheme.primary.copy(alpha = 0.42f), 1.5.dp, IptvRadius.lg)
                .clickable(onClick = onPick)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.UploadFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.add_pick_file),
                    style = IptvText.emptyTitle.copy(fontSize = 16.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.add_pick_file_desc),
                    style = IptvText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )
                if (state.fileName != null) {
                    Spacer(modifier = Modifier.height(IptvSpacing.md))
                    InfoPill(
                        text = stringResource(R.string.add_file_selected, state.fileName),
                        highlighted = true
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(15.dp))
        NameField(value = state.name, onNameChange = onNameChange)
    }
}

@Composable
private fun TextTab(
    state: AddSourceUiState,
    onNameChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onExpand: () -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)) {
        NameField(value = state.name, onNameChange = onNameChange)
        Spacer(modifier = Modifier.height(IptvSpacing.md))
        FieldBlock(title = stringResource(R.string.add_text_input)) {
        OutlinedTextField(
            value = state.content,
            onValueChange = onContentChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
            trailingIcon = {
                IconButton(onClick = onExpand) {
                    Icon(
                        imageVector = Icons.Filled.Fullscreen,
                        contentDescription = stringResource(R.string.add_text_expand),
                        tint = BrandBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            placeholder = {
                Text(
                    text = stringResource(R.string.add_text_input_hint),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            shape = RoundedCornerShape(IptvRadius.cardTight),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = glassSurfaceColor(),
                unfocusedContainerColor = glassSurfaceColor(),
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                unfocusedBorderColor = glassBorderColor()
            )
        )
        }
    }
}

@Composable
private fun UrlTab(
    state: AddSourceUiState,
    onNameChange: (String) -> Unit,
    onUrlChange: (String) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)) {
        NameField(value = state.name, onNameChange = onNameChange)
        Spacer(modifier = Modifier.height(IptvSpacing.md))
        FieldBlock(title = stringResource(R.string.add_url_input)) {
        OutlinedTextField(
            value = state.url,
            onValueChange = onUrlChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.add_url_input_hint)) },
            singleLine = true,
            shape = RoundedCornerShape(IptvRadius.cardTight),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Go
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = glassSurfaceColor(),
                unfocusedContainerColor = glassSurfaceColor(),
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                unfocusedBorderColor = glassBorderColor()
            )
        )
        }
        Spacer(modifier = Modifier.height(10.dp))
        NetworkTestRow(url = state.url)
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(IptvSpacing.xs)) {
            InfoPill(text = "M3U / M3U8")
            InfoPill(text = "TXT")
            InfoPill(text = "HTTP / HTTPS")
        }
    }
}

@Composable
private fun SecondaryAction(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(IptvRadius.button))
            .background(glassSurfaceColor())
            .border(1.dp, glassBorderColor(), RoundedCornerShape(IptvRadius.button))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = IptvText.chip,
            color = if (enabled) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        )
    }
}

/** 虚线描边（截图里的上传卡片边框） */
private fun Modifier.dashedBorder(color: Color, width: Dp, radius: Dp): Modifier = this.drawBehind {
    val stroke = Stroke(
        width = width.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()), 0f)
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke.width / 2, stroke.width / 2),
        size = Size(size.width - stroke.width, size.height - stroke.width),
        cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
        style = stroke
    )
}

/** 浅蓝提示条：13sp 灰字，圆角 14dp */
@Composable
private fun HintBar(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BrandBlueSoft)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Filled.Info,
            contentDescription = null,
            tint = BrandBlue,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Spacer(modifier = Modifier.size(10.dp))
        Text(
            text = text,
            style = IptvText.chip.copy(fontWeight = FontWeight.Normal),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
