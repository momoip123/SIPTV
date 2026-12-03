package com.iptv.player

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.mutableStateOf
import com.iptv.player.core.designsystem.theme.IptvTheme
import com.iptv.player.core.storage.SIPTVStorage
import com.iptv.player.core.util.LocaleStore
import com.iptv.player.core.util.wrapLocale
import com.iptv.player.ui.navigation.MainScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    companion object {
        /** 从播放页跳回主界面时指定要打开的一级 tab，例如 "config" */
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        private const val STORAGE_REQUEST_CODE = 2001
    }

    private val requestedTab = mutableStateOf<String?>(null)

    override fun attachBaseContext(newBase: android.content.Context) {
        val tag = LocaleStore.read(newBase)
        super.attachBaseContext(newBase.wrapLocale(tag))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        requestedTab.value = intent?.getStringExtra(EXTRA_OPEN_TAB)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // 页面内容延伸到屏幕边缘，顶栏内部用状态栏高度的内边距让标题落在状态栏下方，
        // 避免标题被状态栏遮挡。
        WindowCompat.setDecorFitsSystemWindows(window, false)

        ensureSiptvFolders()

        setContent {
            IptvTheme {
                MainScreen(
                    requestedTab = requestedTab.value,
                    onTabConsumed = { requestedTab.value = null }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (SIPTVStorage.hasPublicAccess(this)) {
            SIPTVStorage.ensureAll(this)
            lifecycleScope.launch {
                (application as IptvApplication).container.localLogos.refresh()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedTab.value = intent.getStringExtra(EXTRA_OPEN_TAB)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == STORAGE_REQUEST_CODE &&
            grantResults.isNotEmpty() &&
            grantResults.all { it == PackageManager.PERMISSION_GRANTED }
        ) {
            SIPTVStorage.ensureAll(this)
        }
    }

    /** 启动时确保 SIPTV 目录存在；没有公开存储权限时先引导用户授权。 */
    private fun ensureSiptvFolders() {
        if (SIPTVStorage.hasPublicAccess(this)) {
            SIPTVStorage.ensureAll(this)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appSettings = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:$packageName")
            )
            val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            val opened = runCatching { startActivity(appSettings) }
                .recoverCatching { startActivity(fallback) }
                .isSuccess
            if (!opened) {
                Toast.makeText(
                    this,
                    "请在系统设置中授予文件访问权限，才能创建 SIPTV 文件夹",
                    Toast.LENGTH_LONG
                ).show()
            }
        } else if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ),
                STORAGE_REQUEST_CODE
            )
        }
    }
}
