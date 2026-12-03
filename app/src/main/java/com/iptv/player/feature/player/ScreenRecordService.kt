package com.iptv.player.feature.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.iptv.player.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 使用 MediaProjection 录制当前屏幕，录制期间保留前台通知。 */
class ScreenRecordService : Service() {

    private var projection: MediaProjection? = null
    private var recorder: MediaRecorder? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var outputFile: File? = null
    private var audioCapture: PlaybackAudioCapture? = null
    private var pcmFile: File? = null
    private var audioOffsetUs = 0L
    private var audioCaptureFailed = false
    private var videoStartedAtUs = 0L
    private var isRecording = false
    private var isStopping = false
    private var isFinalizing = false

    private val mainHandler = Handler(Looper.getMainLooper())

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            if (isRecording && !isStopping) finishRecording(stopProjection = false)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startRecording(intent)
            ACTION_STOP -> finishRecording(stopProjection = true)
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startRecording(intent: Intent) {
        if (isRecording || isFinalizing) return
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val resultData = resultData(intent)
        if (resultData == null) {
            toast(R.string.player_capture_failed)
            stopSelf()
            return
        }
        try {
            startForegroundNow()
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val mediaProjection = manager.getMediaProjection(resultCode, resultData)
                ?: throw IllegalStateException("MediaProjection unavailable")
            projection = mediaProjection
            mediaProjection.registerCallback(projectionCallback, mainHandler)

            val metrics = resources.displayMetrics
            val scale = minOf(
                1f,
                1920f / maxOf(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(1)
            )
            val width = ((metrics.widthPixels * scale).toInt() / 2 * 2).coerceAtLeast(2)
            val height = ((metrics.heightPixels * scale).toInt() / 2 * 2).coerceAtLeast(2)
            val file = File(
                File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), "SIPTV").apply { mkdirs() },
                "SIPTV_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.mp4"
            )
            outputFile = file

            val mediaRecorder = createRecorder().apply {
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                setVideoSize(width, height)
                setVideoFrameRate(30)
                setVideoEncodingBitRate(8_000_000)
                setOutputFile(file.absolutePath)
                prepare()
            }
            recorder = mediaRecorder
            virtualDisplay = mediaProjection.createVirtualDisplay(
                "SIPTV-ScreenRecord",
                width,
                height,
                metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                mediaRecorder.surface,
                null,
                null
            )
            mediaRecorder.start()
            videoStartedAtUs = System.nanoTime() / 1_000
            audioCaptureFailed = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val pcm = File(file.parentFile, "${file.nameWithoutExtension}.pcm")
                val capture = PlaybackAudioCapture(this, mediaProjection)
                if (capture.start(pcm)) {
                    audioCapture = capture
                    pcmFile = pcm
                    audioOffsetUs = (capture.startedAtUs - videoStartedAtUs).coerceAtLeast(0)
                } else {
                    audioCaptureFailed = true
                    pcm.delete()
                }
            }
            isRecording = true
            _recording.value = true
            toast(R.string.player_record_started)
        } catch (t: Throwable) {
            val currentProjection = projection
            cleanup()
            runCatching { currentProjection?.stop() }
            stopForeground(STOP_FOREGROUND_REMOVE)
            toast(R.string.player_capture_failed)
            stopSelf()
        }
    }

    @Suppress("DEPRECATION")
    private fun resultData(intent: Intent): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }

    @Suppress("DEPRECATION")
    private fun createRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            MediaRecorder()
        }

    private fun startForegroundNow() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun finishRecording(stopProjection: Boolean) {
        if (!isRecording) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        isStopping = true
        isFinalizing = true
        isRecording = false
        _recording.value = false

        val file = outputFile
        val capturedPcm = pcmFile
        val capturedOffset = audioOffsetUs
        val capturedAudioFailed = audioCaptureFailed
        val currentProjection = projection
        audioCapture?.stop()
        audioCapture = null
        pcmFile = null
        runCatching { recorder?.stop() }
        cleanup()
        outputFile = null

        if (stopProjection) {
            runCatching { currentProjection?.stop() }
        }

        // 文件合成与写入相册可能耗时，放到后台线程，避免阻塞主线程导致 ANR。
        updateNotification(saving = true)
        Thread {
            var saved = false
            var audioMuxFailed = capturedAudioFailed
            if (file != null && file.exists() && file.length() > 0) {
                var finalFile = file
                if (capturedPcm != null && capturedPcm.exists() && capturedPcm.length() > 0) {
                    val muxed = File(file.parentFile, "${file.nameWithoutExtension}_mux.mp4")
                    if (ScreenRecordMuxer.mux(file, capturedPcm, capturedOffset, muxed)) {
                        file.delete()
                        finalFile = muxed
                    } else {
                        muxed.delete()
                        audioMuxFailed = true
                    }
                    capturedPcm.delete()
                }
                saveToGallery(finalFile)
                saved = true
            }
            toast(
                when {
                    !saved -> R.string.player_capture_failed
                    audioMuxFailed -> R.string.player_record_audio_failed
                    else -> R.string.player_record_saved
                }
            )
            mainHandler.post {
                if (isFinalizing) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                isFinalizing = false
                isStopping = false
            }
        }.apply { name = "SIPTV-RecordFinalize"; start() }
    }

    private fun cleanup() {
        audioCapture?.stop()
        audioCapture = null
        pcmFile?.delete()
        pcmFile = null
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
        projection = null
    }

    private fun saveToGallery(file: File) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_MOVIES}/SIPTV"
                )
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching
            resolver.openOutputStream(uri)?.use { output ->
                file.inputStream().use { input -> input.copyTo(output) }
            }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            file.delete()
        }
    }

    private fun updateNotification(saving: Boolean) {
        runCatching {
            getSystemService(NotificationManager::class.java)
                .notify(NOTIFICATION_ID, buildNotification(saving))
        }
    }

    private fun buildNotification(saving: Boolean = false): Notification {
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ScreenRecordService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_record)
            .setContentTitle(
                getString(
                    if (saving) R.string.player_notification_saving
                    else R.string.player_notification_recording
                )
            )
            .setContentText(
                getString(
                    if (saving) R.string.player_notification_saving_desc
                    else R.string.player_notification_recording_desc
                )
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .apply {
                if (!saving) addAction(0, getString(R.string.player_record_stop), stopIntent)
            }
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.player_notification_channel),
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun toast(resId: Int) {
        mainHandler.post {
            Toast.makeText(this, resId, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        if (isRecording) {
            isRecording = false
            _recording.value = false
            runCatching { recorder?.stop() }
            cleanup()
        }
        isFinalizing = false
        runCatching { projection?.stop() }
        projection = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "screen_record"
        private const val NOTIFICATION_ID = 1201
        private const val ACTION_START = "com.iptv.player.START_RECORD"
        private const val ACTION_STOP = "com.iptv.player.STOP_RECORD"
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_RESULT_DATA = "result_data"

        private val _recording = MutableStateFlow(false)
        val recording: StateFlow<Boolean> = _recording.asStateFlow()

        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ScreenRecordService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, ScreenRecordService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
