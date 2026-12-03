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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.iptv.player.R
import com.iptv.player.domain.model.AiSubtitleConfig
import com.iptv.player.domain.model.AiSubtitleEngine
import com.iptv.player.feature.player.AiSubtitleClient
import com.iptv.player.feature.player.AiSubtitleTestResult
import com.iptv.player.feature.player.LocalSubtitleModels
import com.iptv.player.ui.components.PillDialogButton
import com.iptv.player.ui.components.PillTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** 我的页的 AI 字幕配置：本地离线模型，或 OpenAI 兼容云端接口。 */
@Composable
internal fun AiSubtitleSettingsDialog(
    initial: AiSubtitleConfig,
    onDismiss: () -> Unit,
    onSave: (AiSubtitleConfig) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enabled by remember(initial) { mutableStateOf(initial.enabled) }
    var engine by remember(initial) { mutableStateOf(initial.engine) }
    var baseUrl by remember(initial) { mutableStateOf(initial.baseUrl) }
    var apiKey by remember(initial) { mutableStateOf(initial.apiKey) }
    var asrModel by remember(initial) { mutableStateOf(initial.asrModel) }
    var translationModel by remember(initial) { mutableStateOf(initial.translationModel) }
    var targetLanguage by remember(initial) { mutableStateOf(initial.targetLanguage) }
    var targetLanguages by remember(initial) {
        mutableStateOf(initial.targetLanguages.toSet().ifEmpty { setOf("zh", "en", "ja") })
    }
    var bilingual by remember(initial) { mutableStateOf(initial.bilingual) }
    var asrPath by remember(initial) { mutableStateOf(initial.asrPath) }
    var translationPath by remember(initial) { mutableStateOf(initial.translationPath) }

    var asrReady by remember { mutableStateOf(LocalSubtitleModels.isAsrReady(context)) }
    var translationReady by remember {
        mutableStateOf(LocalSubtitleModels.isTranslationReady(context))
    }
    var downloading by remember { mutableStateOf(false) }
    var progressText by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<AiSubtitleTestResult?>(null) }

    val invalidUrl = baseUrl.isNotBlank() && !isSubtitleHttpUrl(baseUrl)
    val localTargetsValid = !bilingual || targetLanguages.isNotEmpty()
    val canSave = !testing && !downloading && when (engine) {
        AiSubtitleEngine.LOCAL -> localTargetsValid
        AiSubtitleEngine.CLOUD -> baseUrl.trim().isNotEmpty() && !invalidUrl
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.profile_ai_subtitle)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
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

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.profile_ai_subtitle_engine),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillDialogButton(
                        text = stringResource(R.string.profile_ai_subtitle_engine_local),
                        tone = if (engine == AiSubtitleEngine.LOCAL) PillTone.BRAND
                        else PillTone.NEUTRAL,
                        modifier = Modifier.weight(1f),
                        onClick = { engine = AiSubtitleEngine.LOCAL }
                    )
                    PillDialogButton(
                        text = stringResource(R.string.profile_ai_subtitle_engine_cloud),
                        tone = if (engine == AiSubtitleEngine.CLOUD) PillTone.BRAND
                        else PillTone.NEUTRAL,
                        modifier = Modifier.weight(1f),
                        onClick = { engine = AiSubtitleEngine.CLOUD }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (engine == AiSubtitleEngine.LOCAL) {
                        stringResource(R.string.profile_ai_subtitle_local_hint)
                    } else {
                        stringResource(R.string.profile_ai_subtitle_base_url_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (engine == AiSubtitleEngine.LOCAL) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LocalModelRow(
                        title = stringResource(R.string.profile_ai_subtitle_local_asr),
                        ready = asrReady,
                        enabled = !downloading,
                        onDownload = {
                            downloading = true
                            progressText = "0%"
                            testResult = null
                            scope.launch {
                                val result = LocalSubtitleModels.ensureAsr(context) { progress ->
                                    scope.launch(Dispatchers.Main) {
                                        progressText = "${(progress.fraction * 100).toInt()}%"
                                    }
                                }
                                downloading = false
                                progressText = null
                                asrReady = result.isSuccess
                                if (result.isFailure) {
                                    testResult = AiSubtitleTestResult(
                                        false,
                                        result.exceptionOrNull()?.message ?: "下载失败"
                                    )
                                }
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LocalModelRow(
                        title = stringResource(R.string.profile_ai_subtitle_local_translation),
                        ready = translationReady,
                        enabled = !downloading && targetLanguages.isNotEmpty(),
                        onDownload = {
                            downloading = true
                            progressText = "准备中…"
                            testResult = null
                            scope.launch {
                                val result = LocalSubtitleModels.prepareTranslation(
                                    context,
                                    targetLanguages.toList()
                                ) { label ->
                                    scope.launch(Dispatchers.Main) {
                                        progressText = label
                                    }
                                }
                                downloading = false
                                progressText = null
                                translationReady = result.isSuccess
                                if (result.isFailure) {
                                    testResult = AiSubtitleTestResult(
                                        false,
                                        result.exceptionOrNull()?.message ?: "下载失败"
                                    )
                                }
                            }
                        }
                    )
                    progressText?.let {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.profile_ai_subtitle_target),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "zh" to R.string.profile_ai_subtitle_language_zh,
                            "en" to R.string.profile_ai_subtitle_language_en,
                            "ja" to R.string.profile_ai_subtitle_language_ja
                        ).forEach { (code, label) ->
                            val selected = code in targetLanguages
                            PillDialogButton(
                                text = stringResource(label),
                                tone = if (selected) PillTone.BRAND else PillTone.NEUTRAL,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    targetLanguages = if (selected) {
                                        targetLanguages - code
                                    } else {
                                        targetLanguages + code
                                    }
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.profile_ai_subtitle_local_target_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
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
                    if (invalidUrl) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.profile_weather_api_invalid),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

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
                            label = {
                                Text(stringResource(R.string.profile_ai_subtitle_translation_model))
                            },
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
                }

                Spacer(modifier = Modifier.height(12.dp))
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

                if (engine == AiSubtitleEngine.CLOUD) {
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
                        label = {
                            Text(stringResource(R.string.profile_ai_subtitle_translation_path))
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                PillDialogButton(
                    text = stringResource(
                        when {
                            testing -> R.string.profile_ai_subtitle_local_testing
                            engine == AiSubtitleEngine.LOCAL ->
                                R.string.profile_ai_subtitle_local_test
                            else -> R.string.profile_ai_subtitle_test
                        }
                    ),
                    enabled = canSave,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        testing = true
                        testResult = null
                        scope.launch {
                            val config = buildConfig(
                                enabled, engine, baseUrl, apiKey, asrModel, translationModel,
                                targetLanguage, targetLanguages, bilingual, asrPath, translationPath
                            )
                            val result = if (engine == AiSubtitleEngine.LOCAL) {
                                if (!asrReady) {
                                    AiSubtitleTestResult(
                                        false,
                                        context.getString(R.string.profile_ai_subtitle_local_need_model)
                                    )
                                } else {
                                    // 先真实加载识别模型，再验证翻译，两步都通才算可用
                                    val asrResult = LocalSubtitleModels.testRecognition(context)
                                    if (asrResult.isFailure) {
                                        AiSubtitleTestResult(
                                            false,
                                            asrResult.exceptionOrNull()?.message ?: "识别模型加载失败"
                                        )
                                    } else if (bilingual && !translationReady) {
                                        AiSubtitleTestResult(
                                            false,
                                            context.getString(R.string.profile_ai_subtitle_local_need_translation)
                                        )
                                    } else if (!bilingual) {
                                        AiSubtitleTestResult(true, asrResult.getOrThrow())
                                    } else {
                                        LocalSubtitleModels.testTranslation(context).fold(
                                            onSuccess = {
                                                AiSubtitleTestResult(
                                                    true,
                                                    "${asrResult.getOrThrow()}；翻译「$it」"
                                                )
                                            },
                                            onFailure = {
                                                AiSubtitleTestResult(
                                                    false,
                                                    it.message ?: it.javaClass.simpleName
                                                )
                                            }
                                        )
                                    }
                                }
                            } else {
                                withContext(Dispatchers.IO) {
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
                                        AiSubtitleTestResult(
                                            false,
                                            error.message ?: "未知错误"
                                        )
                                    }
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
                            if (engine == AiSubtitleEngine.LOCAL) {
                                stringResource(R.string.profile_ai_subtitle_local_test_ok, result.message)
                            } else {
                                stringResource(R.string.profile_ai_subtitle_test_ok, result.message)
                            }
                        } else {
                            if (engine == AiSubtitleEngine.LOCAL) {
                                stringResource(
                                    R.string.profile_ai_subtitle_local_test_failed,
                                    result.message
                                )
                            } else {
                                stringResource(R.string.profile_ai_subtitle_test_failed, result.message)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (result.ok) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (engine == AiSubtitleEngine.LOCAL) {
                        stringResource(R.string.profile_ai_subtitle_local_play_hint)
                    } else {
                        stringResource(R.string.profile_ai_subtitle_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            PillDialogButton(
                text = stringResource(R.string.action_save),
                tone = PillTone.BRAND,
                enabled = canSave && (!enabled || canSave),
                onClick = {
                    onSave(
                        buildConfig(
                            enabled, engine, baseUrl, apiKey, asrModel, translationModel,
                            targetLanguage, targetLanguages, bilingual, asrPath, translationPath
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

@Composable
private fun LocalModelRow(
    title: String,
    ready: Boolean,
    enabled: Boolean,
    onDownload: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
        PillDialogButton(
            text = stringResource(
                if (ready) R.string.profile_ai_subtitle_local_ready
                else R.string.profile_ai_subtitle_local_download
            ),
            tone = if (ready) PillTone.NEUTRAL else PillTone.BRAND,
            enabled = enabled && !ready,
            onClick = onDownload
        )
    }
}

private fun buildConfig(
    enabled: Boolean,
    engine: AiSubtitleEngine,
    baseUrl: String,
    apiKey: String,
    asrModel: String,
    translationModel: String,
    targetLanguage: String,
    targetLanguages: Set<String>,
    bilingual: Boolean,
    asrPath: String,
    translationPath: String
): AiSubtitleConfig = AiSubtitleConfig(
    enabled = enabled,
    engine = engine,
    baseUrl = baseUrl.trim(),
    apiKey = apiKey.trim(),
    asrModel = asrModel.trim(),
    translationModel = translationModel.trim(),
    targetLanguage = targetLanguage.trim(),
    targetLanguages = targetLanguages.toList(),
    bilingual = bilingual,
    asrPath = asrPath.trim(),
    translationPath = translationPath.trim()
)

private fun isSubtitleHttpUrl(value: String): Boolean {
    val trimmed = value.trim()
    return trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
}
