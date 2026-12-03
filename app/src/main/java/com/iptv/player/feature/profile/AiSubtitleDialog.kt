package com.iptv.player.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.iptv.player.R
import com.iptv.player.domain.model.AiSubtitleConfig
import com.iptv.player.feature.player.AiSubtitleClient
import com.iptv.player.feature.player.AiSubtitleTestResult
import com.iptv.player.ui.components.PillDialogButton
import com.iptv.player.ui.components.PillTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** 我的页的 AI 字幕配置：接口、模型、目标语言与单语/双语模式。 */
@Composable
internal fun AiSubtitleSettingsDialog(
    initial: AiSubtitleConfig,
    onDismiss: () -> Unit,
    onSave: (AiSubtitleConfig) -> Unit
) {
    val scope = rememberCoroutineScope()
    var enabled by remember(initial) { mutableStateOf(initial.enabled) }
    var baseUrl by remember(initial) { mutableStateOf(initial.baseUrl) }
    var apiKey by remember(initial) { mutableStateOf(initial.apiKey) }
    var asrModel by remember(initial) { mutableStateOf(initial.asrModel) }
    var translationModel by remember(initial) { mutableStateOf(initial.translationModel) }
    var targetLanguage by remember(initial) { mutableStateOf(initial.targetLanguage) }
    var bilingual by remember(initial) { mutableStateOf(initial.bilingual) }
    var asrPath by remember(initial) { mutableStateOf(initial.asrPath) }
    var translationPath by remember(initial) { mutableStateOf(initial.translationPath) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<AiSubtitleTestResult?>(null) }

    val invalidUrl = baseUrl.isNotBlank() && !isHttpUrl(baseUrl)
    val canSave = baseUrl.trim().isNotEmpty() && !invalidUrl && !testing

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.profile_ai_subtitle)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.profile_ai_subtitle_enable),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = {
                        baseUrl = it
                        testResult = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.profile_ai_subtitle_base_url)) },
                    placeholder = { Text("https://api.openai.com/v1") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    isError = invalidUrl,
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        if (invalidUrl) R.string.profile_weather_api_invalid
                        else R.string.profile_ai_subtitle_base_url_hint
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (invalidUrl) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.profile_ai_subtitle_api_key)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = asrModel,
                        onValueChange = { asrModel = it },
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(R.string.profile_ai_subtitle_asr_model)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = translationModel,
                        onValueChange = { translationModel = it },
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(R.string.profile_ai_subtitle_translation_model)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = targetLanguage,
                    onValueChange = { targetLanguage = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.profile_ai_subtitle_target)) },
                    placeholder = { Text("zh / en / ja / auto") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.profile_ai_subtitle_target_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.profile_ai_subtitle_mode),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillDialogButton(
                        text = stringResource(R.string.profile_ai_subtitle_mode_single),
                        tone = if (!bilingual) PillTone.BRAND else PillTone.NEUTRAL,
                        modifier = Modifier.weight(1f),
                        onClick = { bilingual = false }
                    )
                    PillDialogButton(
                        text = stringResource(R.string.profile_ai_subtitle_mode_bilingual),
                        tone = if (bilingual) PillTone.BRAND else PillTone.NEUTRAL,
                        modifier = Modifier.weight(1f),
                        onClick = { bilingual = true }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.profile_ai_subtitle_advanced),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = asrPath,
                    onValueChange = { asrPath = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.profile_ai_subtitle_asr_path)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = translationPath,
                    onValueChange = { translationPath = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.profile_ai_subtitle_translation_path)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))
                PillDialogButton(
                    text = stringResource(
                        if (testing) R.string.profile_ai_subtitle_testing
                        else R.string.profile_ai_subtitle_test
                    ),
                    enabled = canSave,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        testing = true
                        testResult = null
                        scope.launch {
                            val config = buildConfig(
                                enabled, baseUrl, apiKey, asrModel, translationModel,
                                targetLanguage, bilingual, asrPath, translationPath
                            )
                            val result = withContext(Dispatchers.IO) {
                                val client = OkHttpClient.Builder()
                                    .connectTimeout(10, TimeUnit.SECONDS)
                                    .readTimeout(20, TimeUnit.SECONDS)
                                    .build()
                                try {
                                    AiSubtitleClient(client).testTranslation(
                                        config,
                                        targetLanguage.trim()
                                            .takeUnless { it.equals("auto", true) }
                                            .orEmpty()
                                            .ifEmpty { "zh" }
                                    )
                                } catch (error: Exception) {
                                    AiSubtitleTestResult(false, error.message ?: "未知错误")
                                }
                            }
                            testResult = result
                            testing = false
                        }
                    }
                )
                testResult?.let { result ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (result.ok) {
                            stringResource(R.string.profile_ai_subtitle_test_ok, result.message)
                        } else {
                            stringResource(R.string.profile_ai_subtitle_test_failed, result.message)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (result.ok) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.profile_ai_subtitle_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            PillDialogButton(
                text = stringResource(R.string.action_save),
                tone = PillTone.BRAND,
                enabled = canSave && (!enabled || baseUrl.trim().isNotEmpty()),
                onClick = {
                    onSave(
                        buildConfig(
                            enabled, baseUrl, apiKey, asrModel, translationModel,
                            targetLanguage, bilingual, asrPath, translationPath
                        )
                    )
                }
            )
        },
        dismissButton = {
            PillDialogButton(
                text = stringResource(R.string.action_cancel),
                onClick = onDismiss
            )
        }
    )
}

private fun buildConfig(
    enabled: Boolean,
    baseUrl: String,
    apiKey: String,
    asrModel: String,
    translationModel: String,
    targetLanguage: String,
    bilingual: Boolean,
    asrPath: String,
    translationPath: String
): AiSubtitleConfig = AiSubtitleConfig(
    enabled = enabled,
    baseUrl = baseUrl.trim(),
    apiKey = apiKey.trim(),
    asrModel = asrModel.trim(),
    translationModel = translationModel.trim(),
    targetLanguage = targetLanguage.trim(),
    bilingual = bilingual,
    asrPath = asrPath.trim(),
    translationPath = translationPath.trim()
)
