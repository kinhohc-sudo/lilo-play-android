package com.gbdstudio.liloplay.accessibility.gesture

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import androidx.annotation.RequiresApi
import android.util.Log

class AccessibilityGestureExecutor(private val service: AccessibilityService) {

    @RequiresApi(Build.VERSION_CODES.N)
    fun clickAt(rect: Rect): Boolean {
        val x = rect.centerX().toFloat()
        val y = rect.centerY().toFloat()
        
        val path = Path()
        path.moveTo(x, y)
        
        val gestureBuilder = GestureDescription.Builder()
        gestureBuilder.addStroke(GestureDescription.StrokeDescription(path, 0, 100))
        
        return service.dispatchGesture(
            gestureBuilder.build(),
            object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    Log.i("LiloGesture", "GESTURE_COMPLETED x=$x y=$y")
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    Log.e("LiloGesture", "GESTURE_CANCELLED x=$x y=$y")
                }
            },
            null
        )
    }
}
