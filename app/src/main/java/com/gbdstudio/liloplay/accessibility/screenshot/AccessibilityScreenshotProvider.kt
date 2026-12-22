package com.gbdstudio.liloplay.accessibility.screenshot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityService.ScreenshotResult
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.HardwareBuffer
import android.os.Build
import android.util.DisplayMetrics
import android.view.Display
import androidx.annotation.RequiresApi
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.Executor
import kotlin.coroutines.resume

class AccessibilityScreenshotProvider(private val service: AccessibilityService) {

    @RequiresApi(Build.VERSION_CODES.R)
    suspend fun takeScreenshot(): Bitmap? = suspendCancellableCoroutine { continuation ->
        try {
            service.takeScreenshot(
                Display.DEFAULT_DISPLAY,
                service.mainExecutor,
                object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        val buffer = screenshot.hardwareBuffer
                        val bitmap = Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace)
                        buffer.close()
                        val softwareBitmap = bitmap?.copy(Bitmap.Config.ARGB_8888, false)
                        if (continuation.isActive) continuation.resume(softwareBitmap)
                    }

                    override fun onFailure(errorCode: Int) {
                        if (continuation.isActive) continuation.resume(null)
                    }
                }
            )
        } catch (_: SecurityException) {
            if (continuation.isActive) continuation.resume(null)
        } catch (_: RuntimeException) {
            if (continuation.isActive) continuation.resume(null)
        }
    }
}
