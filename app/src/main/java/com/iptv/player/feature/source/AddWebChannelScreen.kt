package com.iptv.player.feature.source

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.iptv.player.ui.components.glassBorderColor
import com.iptv.player.ui.components.glassSurfaceColor
import com.iptv.player.ui.components.IptvFixedTopBarPage
import com.iptv.player.ui.components.PrimaryButton

/**
 * 添加网页频道：粘贴一个 H5 直播页地址，保存后点播会直接全屏播放页面里的视频，
 * 不再显示网页的下载引导、标题和节目单。
 */
@Composable
fun AddWebChannelScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: AddWebChannelViewModel = viewModel(factory = AppViewModels.addWebChannel)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.saved) {
        if (state.saved) onSaved()
    }

    IptvFixedTopBarPage(
        title = stringResource(R.string.add_web_title),
        modifier = Modifier.fillMaxSize(),
        onBack = onBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = IptvSpacing.screenHorizontal)
        ) {
            FieldTitle(stringResource(R.string.add_web_name))
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::onNameChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text(stringResource(R.string.add_web_name_hint)) },
                shape = RoundedCornerShape(IptvRadius.cardTight),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = glassSurfaceColor(),
                    unfocusedContainerColor = glassSurfaceColor(),
                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    unfocusedBorderColor = glassBorderColor()
                )
            )

            Spacer(modifier = Modifier.height(IptvSpacing.lg))

            FieldTitle(stringResource(R.string.add_web_url))
            OutlinedTextField(
                value = state.url,
                onValueChange = viewModel::onUrlChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = state.urlError,
                placeholder = { Text("https://example.com/live.html") },
                shape = RoundedCornerShape(IptvRadius.cardTight),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = glassSurfaceColor(),
                    unfocusedContainerColor = glassSurfaceColor(),
                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    unfocusedBorderColor = glassBorderColor()
                )
            )

            if (state.urlError) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.add_web_url_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(IptvSpacing.md))

            Text(
                text = stringResource(R.string.add_web_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(IptvSpacing.lg))

            PrimaryButton(
                text = stringResource(R.string.add_save),
                onClick = viewModel::save,
                enabled = !state.saving && state.url.isNotBlank()
            )

            if (state.saving) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = IptvSpacing.md),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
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
    }
}

@Composable
private fun FieldTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}
