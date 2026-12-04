package com.iptv.player.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.feature.channel.HeaderWeather
import com.iptv.player.ui.components.PillDialogButton
import com.iptv.player.ui.components.GlassAlertDialog
import com.iptv.player.ui.components.PillTone
import com.iptv.player.ui.components.glassBorderColor
import com.iptv.player.ui.components.glassSurfaceColor
import kotlinx.coroutines.launch

/** 天气接口列表：支持新增、编辑、删除；列表顺序即头部天气的尝试顺序。 */
@Composable
internal fun WeatherApiManagerDialog(
    urls: List<String>,
    onAdd: () -> Unit,
    onEdit: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    onClose: () -> Unit
) {
    GlassAlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.profile_weather_api)) },
        text = {
            Column {
                if (urls.isEmpty()) {
                    Text(
                        text = stringResource(R.string.profile_weather_api_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        urls.forEachIndexed { index, url ->
                            WeatherApiRow(
                                url = url,
                                primary = index == 0,
                                onEdit = { onEdit(index) },
                                onDelete = { onDelete(index) }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.profile_weather_api_manager_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            PillDialogButton(
                text = stringResource(R.string.profile_weather_api_add),
                tone = PillTone.BRAND,
                onClick = onAdd
            )
        },
        dismissButton = {
            PillDialogButton(
                text = stringResource(R.string.action_close),
                onClick = onClose
            )
        }
    )
}

@Composable
internal fun WeatherApiRow(
    url: String,
    primary: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0x1FFFFFFF))
            .border(1.dp, glassBorderColor(), shape)
            .padding(start = 12.dp, end = 4.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = apiHost(url) ?: url,
                    style = IptvText.body16.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (primary) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.profile_weather_api_primary),
                        style = IptvText.badge.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = url,
                style = IptvText.caption.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = stringResource(R.string.action_edit),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = stringResource(R.string.action_delete),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** 添加/编辑单个天气接口，并提供「测试接口」按钮验证连通性与解析结果。 */
@Composable
internal fun WeatherApiEditorDialog(
    initialUrl: String,
    isEdit: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var draft by remember(initialUrl) { mutableStateOf(initialUrl) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<WeatherApiTestResult?>(null) }
    val invalidUrl = draft.isNotBlank() && !isHttpUrl(draft)
    val canSave = draft.trim().isNotEmpty() && !invalidUrl && !testing

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        darkPanel = true,
        title = {
            Text(
                stringResource(
                    if (isEdit) R.string.action_edit else R.string.profile_weather_api_add
                )
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = draft,
                    onValueChange = {
                        draft = it
                        testResult = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.profile_weather_api_url)) },
                    placeholder = { Text("https://.../{lat}/{lon}") },
                    singleLine = false,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    isError = invalidUrl,
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(
                        if (invalidUrl) R.string.profile_weather_api_invalid
                        else R.string.profile_weather_api_hint
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (invalidUrl) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                PillDialogButton(
                    text = stringResource(
                        if (testing) R.string.weather_api_testing
                        else R.string.weather_api_test
                    ),
                    enabled = draft.trim().isNotEmpty() && !invalidUrl && !testing,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        testing = true
                        testResult = null
                        scope.launch {
                            try {
                                testResult = testWeatherApi(context, draft.trim())
                            } catch (_: Exception) {
                                testResult = WeatherApiTestResult.NetworkError
                            } finally {
                                testing = false
                            }
                        }
                    }
                )
                testResult?.let { result ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = testResultText(result),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (result is WeatherApiTestResult.Success) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                }
            }
        },
        confirmButton = {
            PillDialogButton(
                text = stringResource(R.string.action_save),
                tone = PillTone.BRAND,
                enabled = canSave,
                onClick = { onSave(draft.trim()) }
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
private fun testResultText(result: WeatherApiTestResult): String = when (result) {
    is WeatherApiTestResult.Success -> stringResource(
        R.string.weather_api_test_ok,
        weatherSummary(result.weather)
    )
    is WeatherApiTestResult.HttpError -> stringResource(
        R.string.weather_api_test_failed,
        stringResource(R.string.weather_api_test_reason_http, result.code)
    )
    WeatherApiTestResult.NetworkError -> stringResource(
        R.string.weather_api_test_failed,
        stringResource(R.string.weather_api_test_reason_network)
    )
    WeatherApiTestResult.InvalidJson -> stringResource(
        R.string.weather_api_test_failed,
        stringResource(R.string.weather_api_test_reason_json)
    )
    WeatherApiTestResult.UnrecognizedResponse -> stringResource(
        R.string.weather_api_test_failed,
        stringResource(R.string.weather_api_test_reason_unrecognized)
    )
    WeatherApiTestResult.NoLocation -> stringResource(
        R.string.weather_api_test_failed,
        stringResource(R.string.weather_api_test_reason_location)
    )
}

private fun weatherSummary(weather: HeaderWeather): String {
    val temperature = weather.temperature?.let { "$it°" }
    val range = if (weather.low != null && weather.high != null) {
        "${weather.low}°~${weather.high}°"
    } else {
        null
    }
    return listOfNotNull(temperature, range).joinToString(" / ").ifEmpty { "—" }
}

internal fun isHttpUrl(value: String): Boolean {
    val trimmed = value.trim()
    val scheme = trimmed.substringBefore("://", "")
    return (scheme.equals("http", true) || scheme.equals("https", true)) &&
        trimmed.substringAfter("://", "").isNotBlank()
}

internal fun apiHost(url: String): String? {
    val trimmed = url.trim()
    val schemeEnd = trimmed.indexOf("://")
    val start = if (schemeEnd >= 0) schemeEnd + 3 else 0
    val end = trimmed.indexOfAny(charArrayOf('/', '?', '#'), start)
        .let { if (it == -1) trimmed.length else it }
    return trimmed.substring(start, end).takeIf { it.isNotBlank() }
}
