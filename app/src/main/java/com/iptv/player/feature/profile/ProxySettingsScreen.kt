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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptv.player.IptvApplication
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.ErrorRed
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.TransparentCardFill
import com.iptv.player.core.designsystem.theme.TransparentCardBorder
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.data.proxy.ProxyProfile
import com.iptv.player.data.proxy.ProxyTestResult
import com.iptv.player.data.proxy.ProxyType
import com.iptv.player.domain.model.PlayerSettings
import com.iptv.player.ui.components.AutoFitText
import com.iptv.player.ui.components.GreenCheckToggle
import com.iptv.player.ui.components.GlassAlertDialog
import com.iptv.player.ui.components.IptvCard
import com.iptv.player.ui.components.IptvFixedTopBarPage
import com.iptv.player.ui.components.InfoPill
import com.iptv.player.ui.components.SettingSwitchRow
import com.iptv.player.ui.components.PillDialogButton
import com.iptv.player.ui.components.PillOptionButton
import com.iptv.player.ui.components.iptvPageGradient
import kotlinx.coroutines.launch

@Composable
fun ProxySettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as IptvApplication).container }
    val profiles by container.proxies.profiles.collectAsStateWithLifecycle()
    val sources by container.sourceRepository.observeSources()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val playerSettings by container.settings.playerSettings
        .collectAsStateWithLifecycle(initialValue = PlayerSettings())
    val scope = rememberCoroutineScope()

    var editing by remember { mutableStateOf<ProxyProfile?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ProxyProfile?>(null) }
    var cardTests by remember { mutableStateOf<Map<Long, ProxyTestResult>>(emptyMap()) }
    var testingIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    Box(modifier = Modifier.fillMaxSize().iptvPageGradient()) {
        IptvFixedTopBarPage(
            modifier = Modifier.fillMaxSize(),
            title = stringResource(R.string.profile_proxy),
            onBack = onBack,
            actions = {
                com.iptv.player.ui.components.IptvIconButton(
                    icon = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.proxy_add),
                    onClick = { editing = null; showEditor = true }
                )
            }
        ) {
            Column(
                modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text(
                    text = stringResource(R.string.proxy_desc),
                    style = IptvText.badge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
                IptvCard(
                    shape = RoundedCornerShape(IptvRadius.cardTight),
                    container = TransparentCardFill,
                    borderColor = TransparentCardBorder
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Text(
                            text = stringResource(R.string.proxy_protocol_title),
                            style = IptvText.caption.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        Text(
                            text = stringResource(R.string.proxy_protocol_desc),
                            style = IptvText.badge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                        )
                        Text(
                            text = stringResource(R.string.proxy_protocol_desc_socks),
                            style = IptvText.badge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                        )
                        Text(
                            text = stringResource(R.string.proxy_protocol_desc_udpxy),
                            style = IptvText.badge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                        )
                        SettingSwitchRow(
                            title = stringResource(R.string.proxy_rtsp_tcp),
                            description = stringResource(R.string.proxy_rtsp_tcp_desc),
                            checked = playerSettings.rtspForceTcp,
                            onCheckedChange = { checked ->
                                scope.launch { container.settings.setRtspForceTcp(checked) }
                            }
                        )
                    }
                }
                if (profiles.isEmpty()) {
                    IptvCard(
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(IptvRadius.cardTight),
                        container = TransparentCardFill,
                        borderColor = TransparentCardBorder
                    ) {
                        AutoFitText(
                            text = stringResource(R.string.proxy_empty),
                            style = IptvText.body15,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            maxLines = 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        )
                    }
                }
                profiles.forEach { profile ->
                    ProxyCard(
                        profile = profile,
                        sourceNames = profile.sourceIds.mapNotNull { id ->
                            sources.firstOrNull { it.id == id }?.name
                        },
                        onToggle = { enabled ->
                            scope.launch { container.proxies.setEnabled(profile.id, enabled) }
                        },
                        onEdit = { editing = profile; showEditor = true },
                        onDelete = { deleteTarget = profile },
                        testResult = cardTests[profile.id],
                        testing = profile.id in testingIds,
                        onTest = {
                            if (profile.id !in testingIds) {
                                scope.launch {
                                    testingIds = testingIds + profile.id
                                    val result = container.proxies.testConnection(profile)
                                    cardTests = cardTests + (profile.id to result)
                                    testingIds = testingIds - profile.id
                                }
                            }
                        }
                    )
                }
                Spacer(modifier = Modifier.height(IptvSpacing.contentBottomInset))
            }
        }
    }

    if (showEditor) {
        ProxyEditorDialog(
            initial = editing,
            sources = sources.map { it.id to it.name },
            onDismiss = { showEditor = false },
            onSave = { profile ->
                scope.launch {
                    container.proxies.addOrUpdate(profile)
                    // 地址改了，旧的测试结论不能继续挂在卡片上冒充“已可用”
                    cardTests = cardTests - profile.id
                    showEditor = false
                }
            }
        )
    }

    deleteTarget?.let { target ->
        GlassAlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.proxy_delete_title)) },
            text = { Text(stringResource(R.string.proxy_delete_desc, target.name)) },
            confirmButton = {
                PillDialogButton(
                    text = stringResource(R.string.action_delete),
                    onClick = {
                        scope.launch { container.proxies.delete(target.id) }
                        deleteTarget = null
                    },
                    tone = com.iptv.player.ui.components.PillTone.DANGER
                )
            },
            dismissButton = {
                PillDialogButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { deleteTarget = null }
                )
            }
        )
    }
}

@Composable
private fun ProxyCard(
    profile: ProxyProfile,
    sourceNames: List<String>,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    testResult: ProxyTestResult?,
    testing: Boolean,
    onTest: () -> Unit
) {
    IptvCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit),
        shape = RoundedCornerShape(IptvRadius.cardTight),
        container = TransparentCardFill,
        borderColor = TransparentCardBorder
    ) {
        Column(modifier = Modifier.padding(start = 13.dp, end = 13.dp, top = 10.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = profile.name,
                    style = IptvText.cardTitle.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                InfoPill(
                    text = if (profile.type == ProxyType.SOCKS5) "SOCKS5" else "HTTP",
                    highlighted = profile.enabled
                )
                Spacer(modifier = Modifier.size(8.dp))
                GreenCheckToggle(
                    active = profile.enabled,
                    size = 26.dp,
                    contentDescription = profile.name,
                    onClick = { onToggle(!profile.enabled) }
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = profile.displayAddress,
                    style = IptvText.badge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(
                        if (testing) {
                            R.string.proxy_testing
                        } else if (profile.type == ProxyType.SOCKS5) {
                            R.string.proxy_network_test
                        } else {
                            R.string.proxy_test
                        }
                    ),
                    style = IptvText.badge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (testing) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !testing, onClick = onTest)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            testResult?.let { result ->
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(
                        if (result.success) R.string.proxy_test_ok else R.string.proxy_test_fail,
                        result.message
                    ),
                    style = IptvText.badge,
                    color = if (result.success) MaterialTheme.colorScheme.onSurface else ErrorRed,
                    maxLines = 2
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (sourceNames.isEmpty()) {
                    stringResource(R.string.proxy_no_source)
                } else {
                    stringResource(R.string.proxy_sources_value, sourceNames.joinToString("、"))
                },
                style = IptvText.badge,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                maxLines = 2
            )
            Spacer(modifier = Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.weight(1f))
                // 固定 1:1 的红色删除键，避免图标被行高拉伸
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x33FF5B6A))
                        .border(1.dp, Color(0x4DFF8A8A), RoundedCornerShape(12.dp))
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = Color(0xFFFF7B86),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProxyEditorDialog(
    initial: ProxyProfile?,
    sources: List<Pair<Long, String>>,
    onDismiss: () -> Unit,
    onSave: (ProxyProfile) -> Unit
) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as IptvApplication).container }
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var host by remember(initial) { mutableStateOf(initial?.host.orEmpty()) }
    var port by remember(initial) { mutableStateOf(initial?.port?.takeIf { it > 0 }?.toString().orEmpty()) }
    var type by remember(initial) { mutableStateOf(initial?.type ?: ProxyType.HTTP) }
    var selectedSources by remember(initial) {
        mutableStateOf(initial?.sourceIds ?: emptySet<Long>())
    }
    var error by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<ProxyTestResult?>(null) }
    val invalidMessage = stringResource(R.string.proxy_error)
    val needSourceMessage = stringResource(R.string.proxy_need_source)
    val scope = rememberCoroutineScope()

    fun buildDraft(): ProxyProfile? {
        val cleanHost = com.iptv.player.data.proxy.ProxyStore.normalizeHost(host)
        // 地址栏里如果连端口一起粘了进来，以那里的端口为准，避免「换了 IP 忘了改端口」
        val parsedPort = com.iptv.player.data.proxy.ProxyStore.explicitPortInHost(host)
            ?: port.toIntOrNull()
            ?: com.iptv.player.data.proxy.ProxyStore.portFromHost(host)
        if (cleanHost.isBlank() || parsedPort == null || parsedPort !in 1..65535) return null
        return ProxyProfile(
            id = initial?.id ?: 0,
            name = com.iptv.player.data.proxy.ProxyStore.resolvedName(
                rawName = name,
                initial = initial,
                host = cleanHost,
                port = parsedPort
            ),
            type = type,
            host = cleanHost,
            port = parsedPort,
            // UI 已不再提供账号密码输入；仅编辑既有 SOCKS5 配置时保留其历史凭据。
            // HTTP 配置即使旧版本存过密码，也不会串到 SOCKS5 上。
            username = initial?.username?.takeIf { initial?.type == ProxyType.SOCKS5 },
            password = initial?.password?.takeIf { initial?.type == ProxyType.SOCKS5 },
            enabled = initial?.enabled ?: true,
            sourceIds = selectedSources
        )
    }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        darkPanel = true,
        title = {
            Text(
                stringResource(
                    if (initial == null) R.string.proxy_add else R.string.proxy_edit
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.proxy_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillOptionButton(
                        text = "HTTP",
                        selected = type == ProxyType.HTTP,
                        onClick = { type = ProxyType.HTTP; testResult = null },
                        modifier = Modifier.weight(1f)
                    )
                    PillOptionButton(
                        text = "SOCKS5",
                        selected = type == ProxyType.SOCKS5,
                        onClick = { type = ProxyType.SOCKS5; testResult = null },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text(stringResource(R.string.proxy_host)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = port,
                    onValueChange = { port = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.proxy_port)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                        PillOptionButton(
                            text = stringResource(
                                if (testing) {
                                    R.string.proxy_testing
                                } else if (type == ProxyType.SOCKS5) {
                                    R.string.proxy_network_test
                                } else {
                                    R.string.proxy_test
                                }
                            ),
                            selected = false,
                            onClick = {
                                if (testing) return@PillOptionButton
                                val draft = buildDraft()
                                if (draft == null) {
                                    error = invalidMessage
                                } else {
                                    error = null
                                    scope.launch {
                                        testing = true
                                        testResult = container.proxies.testConnection(draft)
                                        testing = false
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    testResult?.let { result ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(
                                if (result.success) R.string.proxy_test_ok else R.string.proxy_test_fail,
                                result.message
                            ),
                            style = IptvText.badge,
                            color = if (result.success) MaterialTheme.colorScheme.onSurface else ErrorRed
                        )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.proxy_select_sources),
                        style = IptvText.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (sources.isNotEmpty()) {
                        val allSelected = selectedSources.containsAll(sources.map { it.first })
                        // 省得一个个点：一键把这个代理挂到当前所有节目源上
                        PillOptionButton(
                            text = stringResource(R.string.proxy_select_all),
                            selected = allSelected,
                            onClick = {
                                selectedSources = if (allSelected) {
                                    selectedSources - sources.map { it.first }.toSet()
                                } else {
                                    selectedSources + sources.map { it.first }
                                }
                                error = null
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (sources.isEmpty()) {
                    Text(
                        text = stringResource(R.string.proxy_no_sources_available),
                        style = IptvText.badge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                }
                sources.forEach { (id, sourceName) ->
                    val checked = id in selectedSources
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedSources = if (checked) selectedSources - id else selectedSources + id
                            }
                            .padding(vertical = 7.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GreenCheckToggle(
                            active = checked,
                            contentDescription = sourceName,
                            onClick = {
                                selectedSources = if (checked) {
                                    selectedSources - id
                                } else {
                                    selectedSources + id
                                }
                            },
                            size = 22.dp
                        )
                        Spacer(modifier = Modifier.size(9.dp))
                        Text(
                            text = sourceName,
                            style = IptvText.body15,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
                error?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = it, color = ErrorRed, style = IptvText.badge)
                }
            }
        },
        confirmButton = {
            PillDialogButton(
                text = stringResource(R.string.action_save),
                onClick = {
                    val draft = buildDraft()
                    if (draft == null) {
                        error = invalidMessage
                        return@PillDialogButton
                    }
                    if (draft.sourceIds.isEmpty() && sources.isNotEmpty()) {
                        error = needSourceMessage
                        return@PillDialogButton
                    }
                    onSave(draft)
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
