package com.gbdstudio.liloplay.accessibility

import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import androidx.core.app.NotificationCompat
import com.gbdstudio.liloplay.MainActivity

import com.gbdstudio.liloplay.accessibility.execution.ExecutionLayer
import com.gbdstudio.liloplay.accessibility.gesture.AccessibilityGestureExecutor
import com.gbdstudio.liloplay.core.model.DetectionResult
import com.gbdstudio.liloplay.core.rules.ContinueWatchingRuleEngine
import com.gbdstudio.liloplay.data.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class LiloAccessibilityService : AccessibilityService() {
    companion object {
        private const val TAG = "LiloPlayService"
        private const val TV_NOTIFICATION_CHANNEL = "lilo_play_monitor"
        private const val TV_NOTIFICATION_ID = 2107
        private const val ACTION_COOLDOWN_MS = 20_000L
        private const val TV_USER_GUARD_MS = 180_000L
        private const val TV_PAUSE_CONFIRM_MS = 15_000L
        private const val TV_PLAYBACK_MEMORY_MS = 180_000L
        private const val NETFLIX_TV_PACKAGE = "com.netflix.ninja"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private val checking = AtomicBoolean(false)
    private val ruleEngine = ContinueWatchingRuleEngine()

    private lateinit var settings: SettingsRepository
    private lateinit var orchestrator: ContinueWatchingOrchestrator
    private lateinit var executionLayer: ExecutionLayer

    @Volatile private var monitoringEnabled = false
    private var serviceConnected = false
    private var eventJob: Job? = null
    private var lastActionAt = 0L
    private var lastHumanKeyAt = System.currentTimeMillis()
    private var lastTvPlaybackAt = 0L
    private var tvPausedAt = 0L
    private var tvRecoveryAttempted = false

    private val isTvDevice: Boolean by lazy {
        packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }

    private val watchdog = object : Runnable {
        override fun run() {
            if (!serviceConnected) return
            if (monitoringEnabled && checking.compareAndSet(false, true)) {
                scope.launch {
                    try {
                        checkActiveScreen("WATCHDOG")
                    } catch (cancelled: CancellationException) {
                        Log.d(TAG, "Watchdog analysis cancelled")
                    } catch (error: Throwable) {
                        Log.w(TAG, "Watchdog analysis failed safely", error)
                    } finally {
                        checking.set(false)
                    }
                }
            }
            handler.postDelayed(this, if (isTvDevice) 3_000L else 2_000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        settings = SettingsRepository(this)
        orchestrator = ContinueWatchingOrchestrator(this, ruleEngine)
        executionLayer = ExecutionLayer(this, AccessibilityGestureExecutor(this))

        scope.launch {
            settings.monitoringEnabled.collectLatest { enabled ->
                monitoringEnabled = enabled
                if (!enabled) {
                    eventJob?.cancel()
                    resetTvPlaybackMemory()
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceConnected = true
        if (isTvDevice) startTvForegroundNotification()
        handler.removeCallbacks(watchdog)
        handler.post(watchdog)
        Log.i(TAG, "Accessibility service connected; monitoringEnabled=" + monitoringEnabled)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!monitoringEnabled) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_VIEW_FOCUSED) return

        val packageName = event.packageName?.toString() ?: return
        if (!com.gbdstudio.liloplay.isSupportedPlaybackPackage(packageName)) return
        if (eventJob?.isActive == true) return

        eventJob = scope.launch {
            delay(450L)
            val root = rootInActiveWindow ?: return@launch
            checkScreen(root, packageName)
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (isTvDevice && event.action == KeyEvent.ACTION_DOWN) {
            lastHumanKeyAt = System.currentTimeMillis()
            resetTvPlaybackMemory()
            Log.d(TAG, "Human TV input observed; automatic recovery paused")
        }
        // Lilo observes keys but never consumes them.
        return false
    }

    private suspend fun checkActiveScreen(source: String) {
        val root = rootInActiveWindow ?: windows
            .asSequence()
            .filter { it.isActive || it.isFocused }
            .mapNotNull { it.root }
            .firstOrNull()
            ?: return

        val packageName = root.packageName?.toString() ?: return
        if (!com.gbdstudio.liloplay.isSupportedPlaybackPackage(packageName)) return
        Log.d(TAG, "Check source=" + source + " package=" + packageName)

        if (isTvDevice && packageName == NETFLIX_TV_PACKAGE) {
            monitorNetflixTvPlayback()
            return
        }

        resetTvPlaybackMemory()
        checkScreen(root, packageName)
    }

    private suspend fun checkScreen(
        root: android.view.accessibility.AccessibilityNodeInfo,
        packageName: String
    ) {
        if (!monitoringEnabled) return
        if (isTvDevice && packageName == NETFLIX_TV_PACKAGE) return

        val result = try {
            orchestrator.process(root, packageName, root.windowId)
        } catch (error: Exception) {
            Log.w(TAG, "Screen analysis failed safely", error)
            return
        }

        if (!result.detection.isMatch || !result.canExecuteAction) return
        executeValidatedAction(result)
    }

    private fun executeValidatedAction(
        result: ContinueWatchingOrchestrator.OrchestrationResult
    ): Boolean {
        if (!monitoringEnabled) return false
        val now = System.currentTimeMillis()
        if (now - lastActionAt < ACTION_COOLDOWN_MS) return false

        val executed = executionLayer.execute(result)
        if (executed) {
            lastActionAt = now
            Log.i(TAG, "Validated continuation action dispatched via " + result.path)
        } else {
            Log.w(TAG, "Validated target could not be activated via " + result.path)
        }
        return executed
    }

    private fun monitorNetflixTvPlayback() {
        val now = System.currentTimeMillis()
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        if (audioManager.isMusicActive) {
            lastTvPlaybackAt = now
            tvPausedAt = 0L
            tvRecoveryAttempted = false
            return
        }

        if (lastTvPlaybackAt == 0L || now - lastTvPlaybackAt > TV_PLAYBACK_MEMORY_MS) return
        if (now - lastHumanKeyAt < TV_USER_GUARD_MS) return
        if (tvRecoveryAttempted) return

        if (tvPausedAt == 0L) {
            tvPausedAt = now
            return
        }
        if (now - tvPausedAt < TV_PAUSE_CONFIRM_MS) return

        // One PLAY event is safer than PLAY_PAUSE; there are no repeated retries.
        tvRecoveryAttempted = true
        val result = ContinueWatchingOrchestrator.OrchestrationResult(
            path = ContinueWatchingOrchestrator.DetectionPath.PATH3_MEDIA_PLAY,
            detection = DetectionResult(true),
            canExecuteAction = true,
            reason = "TV_UNATTENDED_PAUSE"
        )
        executeValidatedAction(result)
    }

    private fun resetTvPlaybackMemory() {
        lastTvPlaybackAt = 0L
        tvPausedAt = 0L
        tvRecoveryAttempted = false
    }

    private fun startTvForegroundNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                TV_NOTIFICATION_CHANNEL,
                "Lilo Play na TV",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Mantém o Lilo Play observando a reprodução nesta TV"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, TV_NOTIFICATION_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Lilo Play ativo")
            .setContentText("Monitoramento local de reprodução")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()

        startForeground(TV_NOTIFICATION_ID, notification)
    }

    override fun onInterrupt() {
        Log.i(TAG, "Accessibility service interrupted")
    }

    override fun onDestroy() {
        serviceConnected = false
        handler.removeCallbacks(watchdog)
        eventJob?.cancel()
        orchestrator.close()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        scope.cancel()
        super.onDestroy()
    }
}
