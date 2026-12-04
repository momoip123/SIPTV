package com.iptv.player.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptv.player.R
import com.iptv.player.domain.model.AiSubtitleConfig
import com.iptv.player.feature.player.LocalSubtitleModels
import com.iptv.player.ui.components.PillDialogButton
import com.iptv.player.ui.components.GreenCheckToggle
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.ui.components.IptvFixedTopBarPage
import com.iptv.player.ui.components.iptvPageGradient
import com.iptv.player.ui.components.PillTone
import com.iptv.player.ui.components.glassBorderColor
import com.iptv.player.ui.components.glassSurfaceColor
import kotlinx.coroutines.launch

private data class LocalSubtitleTestResult(val ok: Boolean, val message: String)

internal data class LanguageOption(val code: String, val labelRes: Int)

/** SenseVoiceSmall 实际支持的识别语言；auto 交给模型自己判断。 */
internal val sourceOptions = listOf(
    LanguageOption("auto", R.string.profile_ai_subtitle_language_auto),
    LanguageOption("zh", R.string.profile_ai_subtitle_language_zh),
    LanguageOption("yue", R.string.profile_ai_subtitle_language_yue),
    LanguageOption("en", R.string.profile_ai_subtitle_language_en),
    LanguageOption("ja", R.string.profile_ai_subtitle_language_ja),
    LanguageOption("ko", R.string.profile_ai_subtitle_language_ko)
)

/** ML Kit 本地翻译当前支持的目标语言。 */
internal val targetOptions = listOf(
    LanguageOption("zh", R.string.profile_ai_subtitle_language_zh),
    LanguageOption("en", R.string.profile_ai_subtitle_language_en),
    LanguageOption("ja", R.string.profile_ai_subtitle_language_ja),
    LanguageOption("ko", R.string.profile_ai_subtitle_language_ko),
    LanguageOption("fr", R.string.profile_ai_subtitle_language_fr),
    LanguageOption("de", R.string.profile_ai_subtitle_language_de),
    LanguageOption("es", R.string.profile_ai_subtitle_language_es)
)

/** 我的页的 AI 字幕配置：仅本地离线识别 + 本地翻译。 */
@Composable
internal fun AiSubtitleSettingsContent(
    initial: AiSubtitleConfig,
    onBack: () -> Unit,
    onSave: (AiSubtitleConfig) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enabled by remember(initial) { mutableStateOf(initial.enabled) }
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
    val needsTranslation = bilingual &&
        (sourceLanguage == "auto" || sourceLanguage != targetLanguage)
    val canSave = !testing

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
    LaunchedEffect(sourceLanguage, targetLanguage, bilingual) {
        translationReady = LocalSubtitleModels.isTranslationReady(
            context, sourceLanguage, targetLanguage
        )
        testResult = null
    }

    Box(modifier = Modifier.fillMaxSize().iptvPageGradient()) {
        IptvFixedTopBarPage(
            modifier = Modifier.fillMaxSize(),
            title = stringResource(R.string.profile_ai_subtitle),
            onBack = onBack
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = IptvSpacing.screenHorizontal)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.profile_ai_subtitle_enable),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    GreenCheckToggle(
                        active = enabled,
                        size = 26.dp,
                        contentDescription = stringResource(R.string.profile_ai_subtitle_enable),
                        onClick = { enabled = !enabled }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.profile_ai_subtitle_local_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f)
                )

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.profile_ai_subtitle_language_settings),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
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
                        tint = Color.White.copy(alpha = 0.72f),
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
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.profile_ai_subtitle_bilingual_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                    GreenCheckToggle(
                        active = bilingual,
                        size = 26.dp,
                        contentDescription = stringResource(
                            R.string.profile_ai_subtitle_bilingual
                        ),
                        onClick = { bilingual = !bilingual }
                    )
                }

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

                Spacer(modifier = Modifier.height(14.dp))
                PillDialogButton(
                    text = stringResource(
                        if (testing) R.string.profile_ai_subtitle_local_testing
                        else R.string.profile_ai_subtitle_local_test
                    ),
                    enabled = canSave,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        testing = true
                        testResult = null
                        scope.launch {
                            try {
                                val asrResult = LocalSubtitleModels.testRecognition(context)
                                if (asrResult.isFailure) {
                                    testResult = LocalSubtitleTestResult(
                                        false,
                                        asrResult.exceptionOrNull()?.message
                                            ?: "识别模型加载失败"
                                    )
                                } else if (needsTranslation) {
                                    testResult = LocalSubtitleModels.testTranslation(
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
                                    testResult = LocalSubtitleTestResult(
                                        true,
                                        asrResult.getOrThrow()
                                    )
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
                                R.string.profile_ai_subtitle_local_test_ok,
                                result.message
                            )
                        } else {
                            stringResource(
                                R.string.profile_ai_subtitle_local_test_failed,
                                result.message
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (result.ok) Color.White
                        else MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.profile_ai_subtitle_local_play_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f)
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PillDialogButton(
                        text = stringResource(R.string.action_cancel),
                        modifier = Modifier.weight(1f),
                        onClick = onBack
                    )
                    PillDialogButton(
                        text = stringResource(R.string.action_save),
                        tone = PillTone.BRAND,
                        enabled = canSave,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onSave(
                                AiSubtitleConfig(
                                    enabled = enabled,
                                    sourceLanguage = sourceLanguage,
                                    targetLanguage = targetLanguage,
                                    bilingual = bilingual
                                )
                            )
                        }
                    )
                }
                Spacer(modifier = Modifier.height(IptvSpacing.contentBottomInset))
            }
        }
    }
}

@Composable
internal fun LanguageDropdown(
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
            color = Color.White.copy(alpha = 0.78f)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x1FFFFFFF))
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
                    color = Color.White
                )
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.72f)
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
                style = MaterialTheme.typography.bodySmall,
                color = Color.White
            )
            if (task.active && task.label.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = task.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f)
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
                tint = Color(0xFF34C759),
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
