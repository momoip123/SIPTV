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
 * 台标固定读取手机存储根目录下的 SIPTV/logo（App 自动创建），
 * 既不支持用户自选目录，也不回退到应用专属外置目录。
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
        get() = logoDir().absolutePath

    /** 是否已拿到「所有文件访问」权限；没有权限就读不到固定目录 */
    val hasPublicAccess: Boolean
        get() = SIPTVStorage.hasPublicAccess(context)

    /** 固定的 SIPTV/logo 目录（不存在时尝试创建，失败返回的路径仍然展示给用户） */
    private fun logoDir(): File =
        File(SIPTVStorage.publicRoot(), SIPTVStorage.LOGO).apply { runCatching { mkdirs() } }

    init {
        // 老版本可能存过用户自选目录，这里清掉，避免历史设置继续生效
        scope.launch { runCatching { settings.setLogoFolderUri(null) } }
        refresh()
    }

    /** 重新扫描 SIPTV/logo（目录不存在时自动创建） */
    fun refresh() {
        scope.launch {
            _folderName.value = FOLDER_LABEL
            // 没拿到「所有文件访问」权限时，扫根目录可能抛 SecurityException，
            // 这里必须兜住：协程里漏出去的异常会直接把进程带走（表现为一开 App 就闪退）
            _logos.value = withContext(Dispatchers.IO) {
                runCatching { scanFiles(logoDir().listFiles().orEmpty()) }
                    .onFailure { it.printStackTrace() }
                    .getOrDefault(emptyMap())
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
