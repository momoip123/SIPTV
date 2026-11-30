package com.iptv.player.feature.source

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.di.AppViewModels
import com.iptv.player.ui.components.IptvCard
import com.iptv.player.ui.components.IptvTopBar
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
            snackbarHostState.showSnackbar(message)
            if (event is AddSourceEvent.Saved) {
                delay(700)
                viewModel.reset()
                onSaved()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                    onContentChange = viewModel::onContentChange
                )

                ImportTab.URL -> UrlTab(
                    state = state,
                    onNameChange = viewModel::onNameChange,
                    onUrlChange = viewModel::onUrlChange
                )
            }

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

            Spacer(modifier = Modifier.height(IptvSpacing.xl))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = IptvSpacing.screenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(IptvSpacing.md)
            ) {
                if (state.tab != ImportTab.FILE) {
                    SecondaryAction(
                        text = stringResource(R.string.add_parse),
                        enabled = !state.isParsing && !state.isSaving,
                        onClick = viewModel::parse,
                        modifier = Modifier.weight(1f)
                    )
                }
                PrimaryButton(
                    text = stringResource(R.string.add_save),
                    onClick = viewModel::save,
                    enabled = !state.isSaving && !state.isParsing,
                    modifier = Modifier.weight(1f)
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

            Spacer(modifier = Modifier.height(IptvSpacing.xxxl))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(IptvSpacing.lg)
        )
    }
}

@Composable
private fun ImportTabRow(
    selected: ImportTab,
    onSelect: (ImportTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(IptvSpacing.sm)
    ) {
        ImportTabItem(
            label = stringResource(R.string.add_tab_file),
            icon = Icons.Filled.UploadFile,
            selected = selected == ImportTab.FILE,
            onClick = { onSelect(ImportTab.FILE) },
            modifier = Modifier.weight(1f)
        )
        ImportTabItem(
            label = stringResource(R.string.add_tab_text),
            icon = Icons.Filled.TextSnippet,
            selected = selected == ImportTab.TEXT,
            onClick = { onSelect(ImportTab.TEXT) },
            modifier = Modifier.weight(1f)
        )
        ImportTabItem(
            label = stringResource(R.string.add_tab_url),
            icon = Icons.Filled.CloudDownload,
            selected = selected == ImportTab.URL,
            onClick = { onSelect(ImportTab.URL) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ImportTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(IptvRadius.sm))
            .clickable(onClick = onClick),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
        else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(IptvRadius.sm),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = IptvSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.size(IptvSpacing.xs))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NameField(value: String, onNameChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onNameChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.add_source_name)) },
        placeholder = { Text(stringResource(R.string.add_source_name_hint)) },
        singleLine = true,
        shape = RoundedCornerShape(IptvRadius.sm),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
        )
    )
}

@Composable
private fun FileTab(
    state: AddSourceUiState,
    onPick: () -> Unit,
    onNameChange: (String) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)) {
        IptvCard(onClick = onPick) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(IptvSpacing.xxl),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(IptvRadius.pill),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.UploadFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(IptvSpacing.md)
                            .size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(IptvSpacing.md))
                Text(
                    text = stringResource(R.string.add_pick_file),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(IptvSpacing.xs))
                Text(
                    text = stringResource(R.string.add_pick_file_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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

        Spacer(modifier = Modifier.height(IptvSpacing.lg))
        NameField(value = state.name, onNameChange = onNameChange)
    }
}

@Composable
private fun TextTab(
    state: AddSourceUiState,
    onNameChange: (String) -> Unit,
    onContentChange: (String) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)) {
        NameField(value = state.name, onNameChange = onNameChange)
        Spacer(modifier = Modifier.height(IptvSpacing.md))
        OutlinedTextField(
            value = state.content,
            onValueChange = onContentChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
            label = { Text(stringResource(R.string.add_text_input)) },
            placeholder = {
                Text(
                    text = stringResource(R.string.add_text_input_hint),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            shape = RoundedCornerShape(IptvRadius.sm),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )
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
        OutlinedTextField(
            value = state.url,
            onValueChange = onUrlChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.add_url_input)) },
            placeholder = { Text(stringResource(R.string.add_url_input_hint)) },
            singleLine = true,
            shape = RoundedCornerShape(IptvRadius.sm),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Go
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )
        Spacer(modifier = Modifier.height(IptvSpacing.sm))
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
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(IptvRadius.sm))
            .clickable(enabled = enabled, onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(IptvRadius.sm)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
        }
    }
}
