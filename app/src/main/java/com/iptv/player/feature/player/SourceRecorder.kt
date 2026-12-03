package com.iptv.player.feature.player

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.EGLExt
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.Surface
import android.view.SurfaceView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 直接录制播放器 SurfaceView 上的实时画面，并从 ExoPlayer 解码后的音频中旁路一份 PCM。
 * 不使用 MediaProjection，不需要投屏/录屏授权。
 */
class SourceRecorder(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val _recording = MutableStateFlow(false)
    val recording: StateFlow<Boolean> = _recording.asStateFlow()
    private val _recordingStartedAt = MutableStateFlow(0L)
    val recordingStartedAt: StateFlow<Long> = _recordingStartedAt.asStateFlow()
    val isFinalizing: Boolean get() = finalizing

    private var surfaceView: SurfaceView? = null
    private var outputFile: File? = null
    private var pcmFile: File? = null
    private var encoder: MediaCodec? = null
    private var encoderSurface: Surface? = null
    private var muxer: MediaMuxer? = null
    private var videoTrack = -1
    private var muxerStarted = false
    private var drainFailed = false
    private var glThread: HandlerThread? = null
    private var glHandler: Handler? = null
    private var width = 0
    private var height = 0
    @Volatile private var running = false
    @Volatile private var finalizing = false
    @Volatile private var released = false
    private var videoStartUs = 0L
    private var audioStarted = false
    @Volatile private var capturedAudio: RecordingAudioTap.CapturedAudio? = null
    private var onFinish: ((Boolean, Boolean) -> Unit)? = null

    private var bitmap: Bitmap? = null
    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var eglConfig: EGLConfig? = null
    private var program = 0
    private var texture = 0
    private var positionBuffer: FloatBuffer? = null
    private var texCoordBuffer: FloatBuffer? = null
    private var positionLocation = -1
    private var texCoordLocation = -1
    private var textureLocation = -1
    private var copyInFlight = false
    private var firstFrame = true
    private var glReady = false

    fun start(
        view: SurfaceView,
        videoWidth: Int,
        videoHeight: Int,
        onFinish: ((Boolean, Boolean) -> Unit)? = null
    ): Boolean {
        if (running || finalizing || released) return false
        val requestedWidth = if (videoWidth > 0) videoWidth else view.width
        val requestedHeight = if (videoHeight > 0) videoHeight else view.height
        if (requestedWidth <= 0 || requestedHeight <= 0) return false
        val longest = maxOf(requestedWidth, requestedHeight)
        val scale = if (longest > 1920) 1920f / longest else 1f
        width = even((requestedWidth * scale).toInt())
        height = even((requestedHeight * scale).toInt())
        surfaceView = view
        this.onFinish = onFinish
        copyInFlight = false
        firstFrame = true
        glReady = false
        muxerStarted = false
        drainFailed = false
        videoStartUs = 0L
        audioStarted = false
        capturedAudio = null
        recordingAudioReset()

        val movieDir = File(
            appContext.getExternalFilesDir(Environment.DIRECTORY_MOVIES),
            "SIPTV"
        ).apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val video = File(movieDir, "SIPTV_${stamp}.mp4")
        val pcm = File(movieDir, "SIPTV_${stamp}.pcm")
        outputFile = video
        pcmFile = pcm

        return runCatching {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                )
                setInteger(MediaFormat.KEY_BIT_RATE, 8_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, 30)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            val videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            videoEncoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = videoEncoder.createInputSurface()
            videoEncoder.start()
            encoder = videoEncoder
            encoderSurface = inputSurface
            muxer = MediaMuxer(video.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val thread = HandlerThread("SIPTV-SourceRecord").apply { start() }
            glThread = thread
            val handler = Handler(thread.looper)
            glHandler = handler
            val ready = CountDownLatch(1)
            handler.post {
                glReady = runCatching { initGl() }.getOrDefault(false)
                ready.countDown()
            }
            if (!ready.await(2, TimeUnit.SECONDS) || !glReady) {
                throw IllegalStateException("OpenGL 初始化失败")
            }
            bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            running = true
            _recordingStartedAt.value = SystemClock.elapsedRealtime()
            _recording.value = true
            handler.post(captureRunnable)
            true
        }.getOrElse {
            releaseResources()
            cleanupFiles()
            false
        }
    }

    fun stop(onFinish: ((Boolean, Boolean) -> Unit)? = null) {
        if (!running) {
            if (!finalizing) onFinish?.invoke(false, false)
            return
        }
        if (onFinish != null) this.onFinish = onFinish
        running = false
        _recording.value = false
        _recordingStartedAt.value = 0L
        finalizing = true
        glHandler?.removeCallbacks(captureRunnable)
        capturedAudio = RecordingAudioTap.stop()
        val handler = glHandler
        if (handler == null) {
            finishRecording()
        } else {
            handler.post { finishGl() }
        }
    }

    private fun recordingAudioReset() {
        // 只清理上一个临时文件；音频 Tap 的 On/Off 由 start/stop 控制
        capturedAudio?.file?.delete()
    }

    private val captureRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            val view = surfaceView ?: return
            val frame = bitmap ?: return
            val handler = glHandler ?: return
            if (copyInFlight) {
                handler.postDelayed(this, 8)
                return
            }
            copyInFlight = true
            PixelCopy.request(
                view,
                frame,
                { result ->
                    copyInFlight = false
                    if (!running) return@request
                    if (result != PixelCopy.SUCCESS) {
                        stop()
                        return@request
                    }
                    val capturedAtUs = System.nanoTime() / 1_000
                    if (firstFrame || videoStartUs == 0L) {
                        firstFrame = false
                        videoStartUs = capturedAtUs
                    }
                    if (!audioStarted) {
                        audioStarted = pcmFile?.let { RecordingAudioTap.start(it, capturedAtUs) } == true
                    }
                    val ptsUs = (capturedAtUs - videoStartUs).coerceAtLeast(0L)
                    val drawn = runCatching { drawFrame(ptsUs) }.getOrDefault(false)
                    if (!drawn) {
                        stop()
                        return@request
                    }
                    drainEncoder(false)
                    if (running) handler.postDelayed(this, 33)
                },
                handler
            )
        }
    }

    private fun initGl(): Boolean {
        // EGL display/context 在多次录制之间复用，避免第二次录制重新初始化 EGL 失败。
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) return false
            val version = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
                eglDisplay = EGL14.EGL_NO_DISPLAY
                return false
            }
            val attributes = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGLExt.EGL_RECORDABLE_ANDROID, 1,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            if (!EGL14.eglChooseConfig(
                    eglDisplay, attributes, 0, configs, 0, 1, count, 0
                ) || count[0] <= 0
            ) {
                return false
            }
            eglConfig = configs[0] ?: return false
            eglContext = EGL14.eglCreateContext(
                eglDisplay,
                eglConfig,
                EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE),
                0
            )
            if (eglContext == EGL14.EGL_NO_CONTEXT) return false
        }
        val config = eglConfig ?: return false
        val surface = encoderSurface ?: return false
        eglSurface = EGL14.eglCreateWindowSurface(
            eglDisplay,
            config,
            surface,
            intArrayOf(EGL14.EGL_NONE),
            0
        )
        if (eglSurface == EGL14.EGL_NO_SURFACE) return false
        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return false

        program = createProgram()
        if (program == 0) return false
        texture = createTexture()
        positionLocation = GLES20.glGetAttribLocation(program, "aPosition")
        texCoordLocation = GLES20.glGetAttribLocation(program, "aTexCoord")
        textureLocation = GLES20.glGetUniformLocation(program, "uTexture")
        positionBuffer = floatBuffer(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
        texCoordBuffer = floatBuffer(floatArrayOf(0f, 1f, 1f, 1f, 0f, 0f, 1f, 0f))
        GLES20.glViewport(0, 0, width, height)
        return true
    }

    private fun createProgram(): Int {
        val vertex = loadShader(
            GLES20.GL_VERTEX_SHADER,
            """
            attribute vec4 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aPosition;
                vTexCoord = aTexCoord;
            }
            """.trimIndent()
        )
        val fragment = loadShader(
            GLES20.GL_FRAGMENT_SHADER,
            """
            precision mediump float;
            varying vec2 vTexCoord;
            uniform sampler2D uTexture;
            void main() {
                gl_FragColor = texture2D(uTexture, vTexCoord);
            }
            """.trimIndent()
        )
        if (vertex == 0 || fragment == 0) return 0
        val result = GLES20.glCreateProgram()
        GLES20.glAttachShader(result, vertex)
        GLES20.glAttachShader(result, fragment)
        GLES20.glLinkProgram(result)
        val status = IntArray(1)
        GLES20.glGetProgramiv(result, GLES20.GL_LINK_STATUS, status, 0)
        GLES20.glDeleteShader(vertex)
        GLES20.glDeleteShader(fragment)
        if (status[0] == 0) {
            GLES20.glDeleteProgram(result)
            return 0
        }
        return result
    }

    private fun loadShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private fun createTexture(): Int {
        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        return textures[0]
    }

    private fun drawFrame(ptsUs: Long): Boolean {
        val frame = bitmap ?: return false
        GLES20.glViewport(0, 0, width, height)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, frame, 0)
        GLES20.glUniform1i(textureLocation, 0)

        GLES20.glEnableVertexAttribArray(positionLocation)
        GLES20.glVertexAttribPointer(positionLocation, 2, GLES20.GL_FLOAT, false, 0, positionBuffer)
        GLES20.glEnableVertexAttribArray(texCoordLocation)
        GLES20.glVertexAttribPointer(texCoordLocation, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(positionLocation)
        GLES20.glDisableVertexAttribArray(texCoordLocation)

        EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, ptsUs * 1_000L)
        return EGL14.eglSwapBuffers(eglDisplay, eglSurface)
    }

    private fun drainEncoder(untilEnd: Boolean) {
        val codec = encoder ?: return
        val info = MediaCodec.BufferInfo()
        val deadline = if (untilEnd) SystemClock.elapsedRealtime() + 4_000L else 0L
        while (true) {
            val outputIndex = codec.dequeueOutputBuffer(info, if (untilEnd) 10_000L else 0L)
            when {
                outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (!muxerStarted) {
                        val videoMuxer = muxer ?: return
                        videoTrack = videoMuxer.addTrack(codec.outputFormat)
                        videoMuxer.start()
                        muxerStarted = true
                    }
                }
                outputIndex >= 0 -> {
                    if (info.size > 0 && muxerStarted) {
                        val buffer = codec.getOutputBuffer(outputIndex)
                        if (buffer != null) {
                            buffer.position(info.offset)
                            buffer.limit(info.offset + info.size)
                            muxer?.writeSampleData(videoTrack, buffer, info)
                        }
                    }
                    codec.releaseOutputBuffer(outputIndex, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        return
                    }
                }
                outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!untilEnd || SystemClock.elapsedRealtime() >= deadline) {
                        return
                    }
                }
            }
            if (untilEnd && SystemClock.elapsedRealtime() >= deadline) {
                drainFailed = true
                return
            }
        }
    }

    private fun finishGl() {
        try {
            runCatching {
                encoder?.signalEndOfInputStream()
                drainEncoder(true)
            }.onFailure { drainFailed = true }
            if (muxerStarted) {
                runCatching { muxer?.stop() }.onFailure { drainFailed = true }
            }
            muxerStarted = false
            runCatching { muxer?.release() }
            muxer = null
            // 先销毁本轮的 EGL window surface 和 GL 资源，EGL display/context 保留给下一次录制。
            runCatching { releaseGlSession() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            encoder = null
            runCatching { encoderSurface?.release() }
            encoderSurface = null
            bitmap?.recycle()
            bitmap = null
        } finally {
            finishRecording()
        }
    }

    /** 只释放当前这一轮的 GL surface/程序，保留 EGL display/context 以便连续录制。 */
    private fun releaseGlSession() {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            if (program != 0) {
                runCatching { GLES20.glDeleteProgram(program) }
                program = 0
            }
            if (texture != 0) {
                runCatching { GLES20.glDeleteTextures(1, intArrayOf(texture), 0) }
                texture = 0
            }
            runCatching {
                EGL14.eglMakeCurrent(
                    eglDisplay,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT
                )
            }
            if (eglSurface != EGL14.EGL_NO_SURFACE) {
                runCatching { EGL14.eglDestroySurface(eglDisplay, eglSurface) }
            }
        }
        eglSurface = EGL14.EGL_NO_SURFACE
        glReady = false
    }

    /** 页面销毁时彻底释放 EGL/录制线程。 */
    fun release() {
        released = true
        _recordingStartedAt.value = 0L
        val handler = glHandler
        if (handler == null) {
            releaseGl()
        } else {
            handler.post { releaseGl() }
        }
    }

    private fun releaseGl() {
        runCatching { releaseGlSession() }
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            if (eglContext != EGL14.EGL_NO_CONTEXT) {
                runCatching { EGL14.eglDestroyContext(eglDisplay, eglContext) }
            }
            runCatching { EGL14.eglTerminate(eglDisplay) }
        }
        eglDisplay = EGL14.EGL_NO_DISPLAY
        eglContext = EGL14.EGL_NO_CONTEXT
        eglConfig = null
        glReady = false
        runCatching { glThread?.quitSafely() }
        glThread = null
        glHandler = null
    }

    private fun finishRecording() {
        try {
            finishRecordingInternal()
        } finally {
            // 无论封装/保存是否异常，都必须解除 finalizing，否则下一次录制会被永久挡住。
            finalizing = false
            _recordingStartedAt.value = 0L
        }
    }

    private fun finishRecordingInternal() {
        val video = outputFile
        val pcm = capturedAudio?.file ?: pcmFile
        val audio = capturedAudio
        var saved = false
        var audioOk = false
        if (video != null && video.exists() && video.length() > 0L) {
            var finalFile = video
            if (audio != null && pcm != null && pcm.exists() && pcm.length() > 0L) {
                val muxed = File(video.parentFile, "${video.nameWithoutExtension}_audio.mp4")
                val offsetUs = (audio.startedAtUs - videoStartUs).coerceAtLeast(0L)
                if (ScreenRecordMuxer.mux(
                        videoFile = video,
                        pcmFile = pcm,
                        audioOffsetUs = offsetUs,
                        sampleRate = audio.sampleRate,
                        channelCount = audio.channelCount,
                        encoding = audio.encoding,
                        outputFile = muxed
                    )
                ) {
                    video.delete()
                    if (muxed.renameTo(video)) {
                        finalFile = video
                    } else {
                        finalFile = muxed
                    }
                    audioOk = true
                } else {
                    muxed.delete()
                }
            }
            saved = saveToGallery(finalFile)
        }
        pcm?.delete()
        outputFile = null
        pcmFile = null
        capturedAudio = null
        finalizing = false
        mainHandler.post {
            onFinish?.invoke(saved, audioOk)
            onFinish = null
        }
    }

    private fun saveToGallery(file: File): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_MOVIES}/SIPTV"
                )
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = appContext.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return false
            resolver.openOutputStream(uri)?.use { output ->
                file.inputStream().use { input -> input.copyTo(output) }
            } ?: return false
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            file.delete()
            true
        }.getOrDefault(false)
    }

    private fun releaseResources() {
        running = false
        _recording.value = false
        runCatching { muxer?.release() }
        muxer = null
        runCatching { encoder?.stop() }
        runCatching { encoder?.release() }
        encoder = null
        runCatching { encoderSurface?.release() }
        encoderSurface = null
        bitmap?.recycle()
        bitmap = null
        releaseGl()
    }

    private fun cleanupFiles() {
        outputFile?.delete()
        pcmFile?.delete()
        outputFile = null
        pcmFile = null
        capturedAudio?.file?.delete()
        capturedAudio = null
        RecordingAudioTap.stop()
        finalizing = false
    }

    private fun even(value: Int): Int = (value / 2 * 2).coerceAtLeast(2)

    private fun floatBuffer(values: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(values.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(values)
                position(0)
            }
}
