package com.example.recording

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.view.WindowManager
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.RuntimeStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScreenRecordService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var mediaRecorder: MediaRecorder? = null
    private var outputPfd: ParcelFileDescriptor? = null
    private var currentOutputUri: Uri? = null
    private var currentDisplayName: String = ""
    private var startTimeMs: Long = 0L
    private var isStopping = false

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopRecordingAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }

                if (resultCode != Activity.RESULT_OK || data == null) {
                    RuntimeStateHolder.setRecordingState(
                        isRecording = false,
                        durationSeconds = 0L,
                        statusMessage = "تم إلغاء إذن تسجيل الشاشة"
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }

                if (mediaProjection != null) {
                    return START_NOT_STICKY
                }
                startForegroundForProjection()
                startRecording(resultCode, data)
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundForProjection() {
        val notification = buildNotification("بدء التسجيل…")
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

    private fun startRecording(resultCode: Int, data: Intent) {
        try {
            val mpManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = mpManager.getMediaProjection(resultCode, data)
                ?: throw IllegalStateException("MediaProjection returned null")
            mediaProjection = projection

            val (width, height, densityDpi) = computeCaptureMetrics()

            // Register callback BEFORE createVirtualDisplay (required on Android 14+)
            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    if (!isStopping) {
                        stopRecordingAndSelf()
                    }
                }

                override fun onCapturedContentResize(newWidth: Int, newHeight: Int) {
                    // Safely resize virtual display if system resizes captured window/orientation
                    val evenW = (newWidth / 2) * 2
                    val evenH = (newHeight / 2) * 2
                    if (evenW >= 240 && evenH >= 240) {
                        runCatching { virtualDisplay?.resize(evenW, evenH, densityDpi) }
                    }
                }
            }, mainHandler)

            val outputPrepared = createMediaStoreVideoOutput()
                ?: throw IllegalStateException("تعذر إنشاء ملف الفيديو في Movies/M_FLOATING")
            currentOutputUri = outputPrepared.first
            outputPfd = outputPrepared.second

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            recorder.apply {
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                setVideoSize(width, height)
                setVideoFrameRate(30)
                setVideoEncodingBitRate(6_000_000)
                setOutputFile(outputPfd!!.fileDescriptor)
                prepare()
            }
            mediaRecorder = recorder

            virtualDisplay = projection.createVirtualDisplay(
                "MFloatingCapture",
                width,
                height,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                recorder.surface,
                null,
                mainHandler
            )

            recorder.start()
            startTimeMs = System.currentTimeMillis()
            RuntimeStateHolder.setRecordingState(
                isRecording = true,
                durationSeconds = 0L,
                statusMessage = "جاري التسجيل • Movies/M_FLOATING"
            )

            timerJob = scope.launch {
                while (isActive) {
                    val elapsed = (System.currentTimeMillis() - startTimeMs) / 1000L
                    RuntimeStateHolder.setRecordingState(
                        isRecording = true,
                        durationSeconds = elapsed,
                        statusMessage = "جاري التسجيل (${formatDuration(elapsed)})"
                    )
                    updateNotification("جاري التسجيل • ${formatDuration(elapsed)}")
                    delay(1000L)
                }
            }
        } catch (ex: Exception) {
            cleanupResources(keepFile = false)
            RuntimeStateHolder.setRecordingState(
                isRecording = false,
                durationSeconds = 0L,
                statusMessage = "تعذر بدء التسجيل: ${ex.localizedMessage ?: "خطأ"}"
            )
            Toast.makeText(
                this,
                "تعذر بدء تسجيل الشاشة: ${ex.localizedMessage ?: "تحقق من الإذن"}",
                Toast.LENGTH_LONG
            ).show()
            stopSelf()
        }
    }

    private fun computeCaptureMetrics(): Triple<Int, Int, Int> {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dm: DisplayMetrics = resources.displayMetrics
        val (rawW, rawH) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            b.width() to b.height()
        } else {
            dm.widthPixels to dm.heightPixels
        }

        // Clamp max edge to 1280 for smooth gaming performance on Redmi 13
        val maxEdge = maxOf(rawW, rawH).coerceAtLeast(1)
        val scale = if (maxEdge > 1280) 1280f / maxEdge else 1f
        val scaledW = ((rawW * scale).toInt() / 2) * 2
        val scaledH = ((rawH * scale).toInt() / 2) * 2
        return Triple(scaledW.coerceAtLeast(320), scaledH.coerceAtLeast(320), dm.densityDpi)
    }

    private fun createMediaStoreVideoOutput(): Pair<Uri, ParcelFileDescriptor>? {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        currentDisplayName = "MFLOATING_$stamp.mp4"

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, currentDisplayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_MOVIES}/M_FLOATING"
                )
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: return null
        val pfd = runCatching { contentResolver.openFileDescriptor(uri, "rw") }.getOrNull()
        if (pfd == null) {
            runCatching { contentResolver.delete(uri, null, null) }
            return null
        }
        return uri to pfd
    }

    private fun stopRecordingAndSelf() {
        if (isStopping) return
        isStopping = true
        timerJob?.cancel()
        val savedUri = currentOutputUri
        val savedName = currentDisplayName
        val success = cleanupResources(keepFile = true)

        if (success && savedUri != null) {
            RuntimeStateHolder.setRecordingState(
                isRecording = false,
                durationSeconds = 0L,
                statusMessage = "تم حفظ التسجيل في Movies/M_FLOATING/$savedName",
                videoUri = savedUri.toString(),
                videoPath = "Movies/M_FLOATING/$savedName"
            )
            Toast.makeText(
                this,
                "تم حفظ الفيديو في Movies/M_FLOATING",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            RuntimeStateHolder.setRecordingState(
                isRecording = false,
                durationSeconds = 0L,
                statusMessage = "توقف التسجيل"
            )
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun cleanupResources(keepFile: Boolean): Boolean {
        var recorderStoppedCleanly = true
        runCatching { mediaRecorder?.stop() }.onFailure { recorderStoppedCleanly = false }
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null

        runCatching { virtualDisplay?.release() }
        virtualDisplay = null

        runCatching { mediaProjection?.stop() }
        mediaProjection = null

        runCatching { outputPfd?.close() }
        outputPfd = null

        currentOutputUri?.let { uri ->
            if (keepFile && recorderStoppedCleanly) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val finalize = ContentValues().apply {
                        put(MediaStore.Video.Media.IS_PENDING, 0)
                    }
                    runCatching { contentResolver.update(uri, finalize, null, null) }
                }
            } else {
                runCatching { contentResolver.delete(uri, null, null) }
            }
        }
        currentOutputUri = null
        return recorderStoppedCleanly
    }

    override fun onDestroy() {
        timerJob?.cancel()
        if (!isStopping) {
            cleanupResources(keepFile = true)
            RuntimeStateHolder.setRecordingState(
                isRecording = false,
                durationSeconds = 0L,
                statusMessage = "جاهز للتسجيل"
            )
        }
        scope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.recording_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.recording_channel_desc)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java)?.notify(
            NOTIFICATION_ID,
            buildNotification(text)
        )
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ScreenRecordService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mfloating)
            .setContentTitle(getString(R.string.recording_notification_title))
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.recording_notification_stop), stopIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "com.example.recording.START"
        const val ACTION_STOP = "com.example.recording.STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        private const val CHANNEL_ID = "m_floating_recording"
        private const val NOTIFICATION_ID = 2002

        fun requestStartFromAnywhere(context: Context) {
            val intent = Intent(context, ScreenCaptureRequestActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            runCatching { context.startActivity(intent) }
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(Intent(context, ScreenRecordService::class.java).setAction(ACTION_STOP))
            }.onFailure {
                runCatching { context.stopService(Intent(context, ScreenRecordService::class.java)) }
            }
        }

        fun formatDuration(seconds: Long): String {
            val m = seconds / 60
            val s = seconds % 60
            return String.format(Locale.US, "%02d:%02d", m, s)
        }
    }
}
