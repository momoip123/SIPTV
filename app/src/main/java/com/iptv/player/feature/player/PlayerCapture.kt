package com.iptv.player.feature.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import com.iptv.player.core.storage.SIPTVStorage
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 截取当前视频画面（只截 Surface，不带播放控件和文字覆盖层）。 */
object PlayerCapture {

    fun capture(context: Context, surfaceView: SurfaceView, onDone: (Boolean) -> Unit) {
        val width = surfaceView.width
        val height = surfaceView.height
        if (width <= 0 || height <= 0) {
            onDone(false)
            return
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        PixelCopy.request(
            surfaceView,
            bitmap,
            { result ->
                val saved = if (result == PixelCopy.SUCCESS) saveImage(context, bitmap) else false
                bitmap.recycle()
                onDone(saved)
            },
            Handler(Looper.getMainLooper())
        )
    }

    private fun saveImage(context: Context, bitmap: Bitmap): Boolean {
        val name = "SIPTV_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.jpg"
        return runCatching {
            val dir = SIPTVStorage.dir(context, SIPTVStorage.PICTURE)
            val file = File(dir, name)
            FileOutputStream(file).use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, output)) return false
            }
            MediaScannerConnection.scanFile(
                context,
                arrayOf(file.absolutePath),
                arrayOf("image/jpeg"),
                null
            )
            true
        }.getOrDefault(false)
    }
}
