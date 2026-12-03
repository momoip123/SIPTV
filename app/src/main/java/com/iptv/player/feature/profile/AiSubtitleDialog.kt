package com.iptv.player.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptv.player.R
import com.iptv.player.domain.model.AiSubtitleConfig
import com.iptv.player.domain.model.AiSubtitleEngine
import com.iptv.player.feature.player.AiSubtitleClient
import com.iptv.player.feature.player.LocalSubtitleModels
import com.iptv.player.ui.components.PillDialogButton
import com.iptv.player.ui.components.PillTone
import com.iptv.player.ui.components.glassBorderColor
import com.iptv.player.ui.components.glassSurfaceColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

private data class LocalSubtitleTestResult(val ok: Boolean, val message: String)

private data class LanguageOption(val code: String, val labelRes: Int)

private val sourceOptions = listOf(
    LanguageOption("auto", R.string.profile_ai_subtitle_language_auto),
    LanguageOption("zh", R.string.profile_ai_subtitle_language_zh),
    LanguageOption("en", R.string.profile_ai_subtitle_language_en),
    LanguageOption("ja", R.string.profile_ai_subtitle_language_ja)
)

private val targetOptions = listOf(
    LanguageOption("zh", R.string.profile_ai_subtitle_language_zh),
    LanguageOption("en", R.string.profile_ai_subtitle_language_en),
    LanguageOption("ja", R.string.profile_ai_subtitle_language_ja)
)

/** 我的页的 AI 字幕配置：只保留本地离线识别 + 本地翻译。 */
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
    var translationModel by remember(initial) {
        mutableStateOf(initial.translationModel)
    }
    var sourceLanguage by remember(initial) {
        mutableStateOf(initial.sourceLanguage.ifEmpty { "auto" })
    }
    var targetLanguage by remember(initial) {
        mutableStateOf(initial.targetLanguage.ifEmpty { "en" })
    }
    var bilingual by remember(initial) { mutableStateOf(initial.bilingual) }

    var asrReady by remember { mutableStateOf(LocalSubtitleModels.isAsrReady(context)) }
    var translationReady by remember {
        mutableStateOf(
            LocalSubtitleModels.isTranslationReady(
                context, initial.sourceLanguage, initial.targetLanguage
            )
        )
    }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<LocalSubtitleTestResult?>(null) }

    val downloadState by LocalSubtitleModels.downloadState.collectAsStateWithLifecycle()
    val asrTask = downloadState.asr
    val translationTask = downloadState.translation
    val downloading = engine == AiSubtitleEngine.LOCAL &&
        (asrTask.active || translationTask.active)
    val needsTranslation = bilingual &&
        (sourceLanguage == "auto" || sourceLanguage != targetLanguage)
    val invalidUrl = baseUrl.isNotBlank() && !isSubtitleHttpUrl(baseUrl)
    val canSave = !testing && when (engine) {
        AiSubtitleEngine.LOCAL -> true
        AiSubtitleEngine.CLOUD -> baseUrl.trim().isNotEmpty() && !invalidUrl
    }

    LaunchedEffect(Unit) {
        asrReady = LocalSubtitleModels.isAsrReady(context)
        translationReady = LocalSubtitleModels.isTranslationReady(
            context, sourceLanguage, targetLanguage
        )
    }

    // 下载完成后立即刷新按钮状态，避免已下载仍显示“下载”
    LaunchedEffect(asrTask.active, asrTask.fraction) {
        if (!asrTask.active) asrReady = LocalSubtitleModels.isAsrReady(context)
    }
    LaunchedEffect(
        translationTask.active,
        translationTask.fraction,
        sourceLanguage,
        targetLanguage
    ) {
        if (!translationTask.active) {
            translationReady = LocalSubtitleModels.isTranslationReady(
                context, sourceLanguage, targetLanguage
            )
        }
    }
    LaunchedEffect(engine, baseUrl, asrModel, translationModel) {
        testResult = null
    }
    LaunchedEffect(sourceLanguage, targetLanguage, bilingual) {
        translationReady = LocalSubtitleModels.isTranslationReady(
            context, sourceLanguage, targetLanguage
        )
        testResult = null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.profile_ai_subtitle)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 540.dp)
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

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.profile_ai_subtitle_engine),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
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
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(
                        if (engine == AiSubtitleEngine.LOCAL) {
                            R.string.profile_ai_subtitle_local_hint
                        } else {
                            R.string.profile_ai_subtitle_api_hint
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.profile_ai_subtitle_language_settings),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    LanguageDropdown(
                        label = stringResource(R.string.profile_ai_subtitle_source_language),
                        selected = sourceOptions.firstOrNull { it.code == sourceLanguage }
                            ?: sourceOptions.first(),
                        options = sourceOptions,
                        modifier = Modifier.weight(1f),
                        onSelect = { sourceLanguage = it.code }
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp)
                    )
                    LanguageDropdown(
                        label = stringResource(R.string.profile_ai_subtitle_target_language),
                        selected = targetOptions.firstOrNull { it.code == targetLanguage }
                            ?: targetOptions.first(),
                        options = targetOptions,
                        modifier = Modifier.weight(1f),
                        onSelect = { targetLanguage = it.code }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.profile_ai_subtitle_bilingual),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.profile_ai_subtitle_bilingual_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = bilingual, onCheckedChange = { bilingual = it })
                }

                if (engine == AiSubtitleEngine.CLOUD) {
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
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
                            text = stringResource(R.string.profile_ai_subtitle_api_invalid_url),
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
                        placeholder = { Text("sk-…") },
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
                            label = {
                                Text(stringResource(R.string.profile_ai_subtitle_asr_model))
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = translationModel,
                            onValueChange = { translationModel = it },
                            modifier = Modifier.weight(1f),
                            label = {
                                Text(
                                    stringResource(
                                        R.string.profile_ai_subtitle_translation_model
                                    )
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.profile_ai_subtitle_api_model_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                Spacer(modifier = Modifier.height(16.dp))
                LocalModelRow(
                    title = stringResource(R.string.profile_ai_subtitle_local_asr),
                    ready = asrReady,
                    task = asrTask,
                    onDownload = {
                        testResult = null
                        LocalSubtitleModels.startAsrDownload(context)
                    }
                )
                asrTask.error?.takeIf { !asrTask.active }?.let { error ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                LocalModelRow(
                    title = stringResource(
                        R.string.profile_ai_subtitle_local_translation_pair,
                        stringResource(
                            (sourceOptions.firstOrNull { it.code == sourceLanguage }
                                ?: sourceOptions.first()).labelRes
                        ),
                        stringResource(
                            (targetOptions.firstOrNull { it.code == targetLanguage }
                                ?: targetOptions.first()).labelRes
                        )
                    ),
                    ready = translationReady,
                    task = translationTask,
                    onDownload = {
                        testResult = null
                        LocalSubtitleModels.startTranslationDownload(
                            context, sourceLanguage, targetLanguage
                        )
                    }
                )
                translationTask.error?.takeIf { !translationTask.active }?.let { error ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                }

                Spacer(modifier = Modifier.height(14.dp))
                PillDialogButton(
                    text = stringResource(
                        when {
                            testing && engine == AiSubtitleEngine.LOCAL ->
                                R.string.profile_ai_subtitle_local_testing
                            testing -> R.string.profile_ai_subtitle_api_testing
                            engine == AiSubtitleEngine.LOCAL ->
                                R.string.profile_ai_subtitle_local_test
                            else -> R.string.profile_ai_subtitle_api_test
                        }
                    ),
                    enabled = canSave,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        testing = true
                        testResult = null
                        scope.launch {
                            try {
                                testResult = if (engine == AiSubtitleEngine.LOCAL) {
                                    val asrResult = LocalSubtitleModels.testRecognition(context)
                                    if (asrResult.isFailure) {
                                        LocalSubtitleTestResult(
                                            false,
                                            asrResult.exceptionOrNull()?.message
                                                ?: "识别模型加载失败"
                                        )
                                    } else if (needsTranslation) {
                                        LocalSubtitleModels.testTranslation(
                                            context, sourceLanguage, targetLanguage
                                        ).fold(
                                            onSuccess = {
                                                LocalSubtitleTestResult(
                                                    true,
                                                    "${asrResult.getOrThrow()}；翻译「$it」"
                                                )
                                            },
                                            onFailure = {
                                                LocalSubtitleTestResult(
                                                    false,
                                                    it.message ?: it.javaClass.simpleName
                                                )
                                            }
                                        )
                                    } else {
                                        LocalSubtitleTestResult(
                                            true,
                                            asrResult.getOrThrow()
                                        )
                                    }
                                } else {
                                    withContext(Dispatchers.IO) {
                                        val config = buildConfig(
                                            enabled, engine, baseUrl, apiKey, asrModel,
                                            translationModel, sourceLanguage, targetLanguage,
                                            bilingual, initial.asrPath,
                                            initial.translationPath
                                        )
                                        val client = AiSubtitleClient(
                                            OkHttpClient.Builder()
                                                .connectTimeout(10, TimeUnit.SECONDS)
                                                .readTimeout(45, TimeUnit.SECONDS)
                                                .build()
                                        )
                                        val asr = client.testRecognition(config)
                                        if (!asr.ok) {
                                            LocalSubtitleTestResult(false, asr.message)
                                        } else if (needsTranslation) {
                                            val translation = client.testTranslation(
                                                config, targetLanguage
                                            )
                                            if (translation.ok) {
                                                LocalSubtitleTestResult(
                                                    true,
                                                    "${asr.message}；翻译「${translation.message}」"
                                                )
                                            } else {
                                                LocalSubtitleTestResult(
                                                    false,
                                                    "识别已连通，翻译失败：${translation.message}"
                                                )
                                            }
                                        } else {
                                            LocalSubtitleTestResult(true, asr.message)
                                        }
                                    }
                                }
                            } finally {
                                testing = false
                            }
                        }
                    }
                )
                testResult?.let { result ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (result.ok) {
                            stringResource(
                                if (engine == AiSubtitleEngine.LOCAL) {
                                    R.string.profile_ai_subtitle_local_test_ok
                                } else {
                                    R.string.profile_ai_subtitle_api_test_ok
                                },
                                result.message
                            )
                        } else {
                            stringResource(
                                if (engine == AiSubtitleEngine.LOCAL) {
                                    R.string.profile_ai_subtitle_local_test_failed
                                } else {
                                    R.string.profile_ai_subtitle_api_test_failed
                                },
                                result.message
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (result.ok) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(
                        if (engine == AiSubtitleEngine.LOCAL) {
                            R.string.profile_ai_subtitle_local_play_hint
                        } else {
                            R.string.profile_ai_subtitle_api_play_hint
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            PillDialogButton(
                text = stringResource(R.string.action_save),
                tone = PillTone.BRAND,
                enabled = canSave,
                onClick = {
                    onSave(
                        buildConfig(
                            enabled = enabled,
                            engine = engine,
                            baseUrl = baseUrl,
                            apiKey = apiKey,
                            asrModel = asrModel,
                            translationModel = translationModel,
                            sourceLanguage = sourceLanguage,
                            targetLanguage = targetLanguage,
                            bilingual = bilingual,
                            asrPath = initial.asrPath,
                            translationPath = initial.translationPath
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
    engine: AiSubtitleEngine,
    baseUrl: String,
    apiKey: String,
    asrModel: String,
    translationModel: String,
    sourceLanguage: String,
    targetLanguage: String,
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
    sourceLanguage = sourceLanguage,
    targetLanguage = targetLanguage,
    bilingual = bilingual,
    asrPath = asrPath,
    translationPath = translationPath
)

private fun isSubtitleHttpUrl(value: String): Boolean {
    val trimmed = value.trim()
    return trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
}

@Composable
private fun LanguageDropdown(
    label: String,
    selected: LanguageOption,
    options: List<LanguageOption>,
    modifier: Modifier = Modifier,
    onSelect: (LanguageOption) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(glassSurfaceColor())
                    .border(1.dp, glassBorderColor(), RoundedCornerShape(14.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(selected.labelRes),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(stringResource(option.labelRes)) },
                        onClick = {
                            expanded = false
                            onSelect(option)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalModelRow(
    title: String,
    ready: Boolean,
    task: LocalSubtitleModels.ModelTask,
    onDownload: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall
            )
            if (task.active && task.label.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = task.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        when {
            task.active -> PillDialogButton(
                text = "${task.percent}%",
                tone = PillTone.BRAND,
                enabled = false,
                onClick = {}
            )
            ready -> Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = stringResource(R.string.profile_ai_subtitle_local_ready),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
            else -> Icon(
                imageVector = Icons.Filled.Error,
                contentDescription = stringResource(R.string.profile_ai_subtitle_local_download),
                tint = Color(0xFFE8A33D),
                modifier = Modifier
                    .size(26.dp)
                    .clickable(onClick = onDownload)
            )
        }
    }
}
