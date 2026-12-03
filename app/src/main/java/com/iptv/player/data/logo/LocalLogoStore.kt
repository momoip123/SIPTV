package com.iptv.player.data.logo

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.iptv.player.core.storage.SIPTVStorage
import com.iptv.player.data.local.SettingsDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.firstOrNull
import java.io.File
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 本地台标库。
 *
 * 用户在「我的 → 台标管理」里选择一个文件夹（SAF 授权的树 URI），
 * 应用扫描该文件夹下的图片，用「文件名去掉扩展名」作为频道名匹配键。
 * 匹配不区分英文大小写，也不受首尾空格影响。
 */
class LocalLogoStore(
    private val context: Context,
    private val settings: SettingsDataStore
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _logos = MutableStateFlow<Map<String, String>>(emptyMap())
    /** 频道名小写键 → 本地图片 URI 字符串 */
    val logos: StateFlow<Map<String, String>> = _logos.asStateFlow()

    private val _folderName = MutableStateFlow<String?>(null)
    val folderName: StateFlow<String?> = _folderName.asStateFlow()

    init {
        scope.launch {
            settings.logoFolderUri.collectLatest { uri ->
                val defaults = loadDefault(context)
                if (uri.isNullOrBlank()) {
                    _folderName.value = "${SIPTVStorage.ROOT_NAME}/${SIPTVStorage.LOGO}"
                    _logos.value = defaults
                } else {
                    _folderName.value = readFolderName(uri)
                    // SIPTV/logo 始终参与匹配，手动选择的文件夹优先覆盖同名台标
                    _logos.value = defaults + load(uri)
                }
            }
        }
    }

    /** 记录用户选中的文件夹并立即扫描；同时申请长期读取权限 */
    suspend fun setFolder(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        settings.setLogoFolderUri(uri.toString())
        _folderName.value = readFolderName(uri.toString())
        _logos.value = loadDefault(context) + load(uri.toString())
    }

    suspend fun clearFolder() {
        settings.setLogoFolderUri(null)
        _folderName.value = "${SIPTVStorage.ROOT_NAME}/${SIPTVStorage.LOGO}"
        _logos.value = loadDefault(context)
    }

    suspend fun refresh() {
        val uri = settings.logoFolderUri.firstOrNull()
        val defaults = loadDefault(context)
        if (uri.isNullOrBlank()) {
            _folderName.value = "${SIPTVStorage.ROOT_NAME}/${SIPTVStorage.LOGO}"
            _logos.value = defaults
        } else {
            _logos.value = defaults + load(uri)
        }
    }

    private suspend fun loadDefault(context: Context): Map<String, String> =
        withContext(Dispatchers.IO) {
            scanFiles(SIPTVStorage.dir(context, SIPTVStorage.LOGO).listFiles().orEmpty())
        }

    private fun scanFiles(files: Array<out File>): Map<String, String> {
        val result = linkedMapOf<String, String>()
        files.forEach { file ->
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

    private suspend fun load(treeUri: String?): Map<String, String> = withContext(Dispatchers.IO) {
        if (treeUri.isNullOrBlank()) return@withContext emptyMap()
        runCatching {
            val tree = DocumentFile.fromTreeUri(context, Uri.parse(treeUri)) ?: return@runCatching emptyMap()
            if (!tree.exists() || !tree.canRead()) return@runCatching emptyMap()
            val result = linkedMapOf<String, String>()
            tree.listFiles().forEach { file ->
                if (!file.isFile) return@forEach
                val name = file.name ?: return@forEach
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext !in IMAGE_EXTENSIONS) return@forEach
                val stem = name.substringBeforeLast('.').trim().lowercase()
                if (stem.isNotEmpty() && !result.containsKey(stem)) {
                    result[stem] = file.uri.toString()
                }
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun readFolderName(treeUri: String): String? = runCatching {
        DocumentFile.fromTreeUri(context, Uri.parse(treeUri))?.name
    }.getOrNull()

    private companion object {
        val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
    }
}
