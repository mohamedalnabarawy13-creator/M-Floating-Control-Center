package com.example.recording

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.example.data.RuntimeStateHolder

/**
 * Translucent Activity strictly used to request official MediaProjection consent
 * when the user presses "Start Recording" from the floating panel or main app.
 */
class ScreenCaptureRequestActivity : ComponentActivity() {

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val serviceIntent = Intent(this, ScreenRecordService::class.java).apply {
                action = ScreenRecordService.ACTION_START
                putExtra(ScreenRecordService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenRecordService.EXTRA_RESULT_DATA, result.data)
            }
            ContextCompat.startForegroundService(this, serviceIntent)
        } else {
            RuntimeStateHolder.setRecordingState(
                isRecording = false,
                durationSeconds = 0L,
                statusMessage = "تم رفض أو إلغاء إذن تسجيل الشاشة"
            )
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mpManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val consentIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            mpManager.createScreenCaptureIntent(
                MediaProjectionConfig.createConfigForDefaultDisplay()
            )
        } else {
            mpManager.createScreenCaptureIntent()
        }
        runCatching {
            captureLauncher.launch(consentIntent)
        }.onFailure {
            RuntimeStateHolder.setRecordingState(
                isRecording = false,
                durationSeconds = 0L,
                statusMessage = "تعذر فتح نافذة إذن تسجيل الشاشة"
            )
            finish()
        }
    }
}
