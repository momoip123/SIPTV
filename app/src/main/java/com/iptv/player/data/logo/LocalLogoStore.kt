package com.iptv.player.data.logo

import android.content.Context
import com.iptv.player.core.storage.SIPTVStorage
import com.iptv.player.data.local.SettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 本地台标库。
 *
 * 台标固定读取 App 自动创建的 SIPTV/logo 文件夹，不再让用户选择目录。
 * 文件名去掉扩展名后作为频道名匹配键（英文不分大小写，首尾空格忽略）。
 */
class LocalLogoStore(
    private val context: Context,
    private val settings: SettingsDataStore
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _logos = MutableStateFlow<Map<String, String>>(emptyMap())
    /** 频道名小写键 → 本地图片路径 */
    val logos: StateFlow<Map<String, String>> = _logos.asStateFlow()

    private val _folderName = MutableStateFlow(FOLDER_LABEL)
    /** 固定目录的展示文案（SIPTV/logo） */
    val folderName: StateFlow<String> = _folderName.asStateFlow()

    /** 台标目录的绝对路径，供页面备注 */
    val folderPath: String
        get() = SIPTVStorage.dir(context, SIPTVStorage.LOGO).absolutePath

    init {
        // 老版本可能存过用户自选目录，这里清掉，避免历史设置继续生效
        scope.launch { runCatching { settings.setLogoFolderUri(null) } }
        refresh()
    }

    /** 重新扫描 SIPTV/logo（目录不存在时自动创建） */
    fun refresh() {
        scope.launch {
            _folderName.value = FOLDER_LABEL
            _logos.value = withContext(Dispatchers.IO) {
                val dir = SIPTVStorage.dir(context, SIPTVStorage.LOGO)
                scanFiles(dir.listFiles().orEmpty())
            }
        }
    }

    private fun scanFiles(files: Array<out File>): Map<String, String> {
        val result = linkedMapOf<String, String>()
        files.sortedBy { it.name }.forEach { file ->
            if (!file.isFile) return@forEach
            val name = file.name
            val ext = name.substringAfterLast('.', "").lowercase()
            if (ext !in IMAGE_EXTENSIONS) return@forEach
            val stem = name.substringBeforeLast('.').trim().lowercase()
            if (stem.isNotEmpty() && !result.containsKey(stem)) {
                result[stem] = file.toURI().toString()
            }
        }
        return result
    }

    companion object {
        const val FOLDER_LABEL = "${SIPTVStorage.ROOT_NAME}/${SIPTVStorage.LOGO}"
        private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
    }
}
