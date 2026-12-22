package com.gbdstudio.liloplay.accessibility.execution

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent
import com.gbdstudio.liloplay.accessibility.ContinueWatchingOrchestrator
import com.gbdstudio.liloplay.accessibility.gesture.AccessibilityGestureExecutor

class ExecutionLayer(
    private val service: AccessibilityService,
    private val gestureExecutor: AccessibilityGestureExecutor
) {
    private val TAG = "LiloExecution"

    fun execute(result: ContinueWatchingOrchestrator.OrchestrationResult): Boolean {
        if (!result.canExecuteAction) {
            Log.d(TAG, "Execution blocked: ${result.reason}")
            return false
        }
        
        return when (result.path) {
            ContinueWatchingOrchestrator.DetectionPath.PATH1_NODE -> {
                val node = result.nodeToClick ?: return false
                val success = clickNode(node)
                if (success) Log.d(TAG, "PATH1_CLICK_SUCCESS") else Log.d(TAG, "PATH1_CLICK_FAILED")
                success
            }
            ContinueWatchingOrchestrator.DetectionPath.PATH2A_VISUAL_NODE -> {
                val node = result.nodeToClick ?: return false
                val success = clickNode(node)
                if (success) Log.d(TAG, "PATH2A_CLICK_SUCCESS") else Log.d(TAG, "PATH2A_CLICK_FAILED")
                success
            }
            ContinueWatchingOrchestrator.DetectionPath.PATH2B_GESTURE -> {
                val point = result.screenPoint ?: return false
                val rect = Rect(point.x - 10, point.y - 10, point.x + 10, point.y + 10)
                val dispatched = gestureExecutor.clickAt(rect)
                if (dispatched) Log.d(TAG, "PATH2B_GESTURE_DISPATCHED")
                dispatched
            }
            ContinueWatchingOrchestrator.DetectionPath.PATH3_MEDIA_PLAY -> {
                val audioManager = service.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY))
                audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY))
                Log.i(TAG, "PATH3_MEDIA_PLAY_DISPATCHED")
                true
            }
        }
    }

    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        var target: AccessibilityNodeInfo? = node
        var clicked = false
        while (target != null && !clicked) {
            if (target.isClickable) {
                clicked = target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            target = target.parent
        }
        return clicked
    }
}
