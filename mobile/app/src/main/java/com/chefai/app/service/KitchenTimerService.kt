package com.chefai.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.chefai.app.MainActivity
import com.chefai.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

data class ActiveKitchenTimer(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val totalSeconds: Int,
    val remainingSeconds: Int,
    val endElapsedRealtimeMs: Long = 0L,
    val isFinished: Boolean = false
) {
    fun formattedTime(): String {
        val safe = remainingSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, mins, secs)
        } else {
            "%02d:%02d".format(mins, secs)
        }
    }
}

object TimerHub {
    const val CHANNEL_ONGOING = "chef_timer_ongoing"
    const val CHANNEL_ALERT = "chef_timer_alert"

    private val _timers = MutableStateFlow<List<ActiveKitchenTimer>>(emptyList())
    val timers: StateFlow<List<ActiveKitchenTimer>> = _timers.asStateFlow()

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return

        val ongoing = NotificationChannel(
            CHANNEL_ONGOING,
            context.getString(R.string.timer_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.timer_channel_desc)
            setShowBadge(false)
        }

        val alert = NotificationChannel(
            CHANNEL_ALERT,
            context.getString(R.string.timer_alert_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.timer_alert_channel_desc)
            enableVibration(true)
        }

        nm.createNotificationChannel(ongoing)
        nm.createNotificationChannel(alert)
    }

    fun startTimer(context: Context, seconds: Int, label: String) {
        if (seconds <= 0) return
        ensureChannels(context)
        val endMs = SystemClock.elapsedRealtime() + seconds * 1_000L
        val newTimer = ActiveKitchenTimer(
            label = label.ifBlank { "Kitchen Timer" },
            totalSeconds = seconds,
            remainingSeconds = seconds,
            endElapsedRealtimeMs = endMs
        )
        _timers.update { it + newTimer }
        val intent = Intent(context, KitchenTimerService::class.java).apply {
            action = KitchenTimerService.ACTION_SYNC
        }
        runCatching {
            ContextCompat.startForegroundService(context, intent)
        }
    }

    fun dismissTimer(context: Context, timerId: String) {
        _timers.update { list -> list.filterNot { it.id == timerId } }
        if (_timers.value.isEmpty()) {
            context.stopService(Intent(context, KitchenTimerService::class.java))
        }
    }

    fun clearAll(context: Context) {
        _timers.value = emptyList()
        context.stopService(Intent(context, KitchenTimerService::class.java))
    }

    internal fun tickOneSecond(nowElapsedMs: Long = SystemClock.elapsedRealtime()): List<ActiveKitchenTimer> {
        val newlyFinished = mutableListOf<ActiveKitchenTimer>()
        _timers.update { list ->
            list.map { timer ->
                if (timer.isFinished) {
                    timer
                } else {
                    val remaining = if (timer.endElapsedRealtimeMs > 0L) {
                        ((timer.endElapsedRealtimeMs - nowElapsedMs + 999L) / 1_000L).toInt()
                    } else {
                        timer.remainingSeconds - 1
                    }
                    if (remaining <= 0) {
                        val done = timer.copy(remainingSeconds = 0, isFinished = true)
                        newlyFinished += done
                        done
                    } else {
                        timer.copy(remainingSeconds = remaining)
                    }
                }
            }
        }
        return newlyFinished
    }
}

class KitchenTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        TimerHub.ensureChannels(this)
        val notification = buildOngoingNotification(TimerHub.timers.value)

        // Guard against ForegroundServiceStartNotAllowedException / OEM notification restrictions on Android 12-15
        val startedForeground = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    ONGOING_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(ONGOING_NOTIFICATION_ID, notification)
            }
            true
        }.getOrDefault(false)

        if (!startedForeground) {
            // Keep ticking cleanly via TimerHub even if OS blocked foreground notification
            startTickingIfNeeded(postNotifications = false)
            return START_NOT_STICKY
        }

        startTickingIfNeeded(postNotifications = true)
        return START_NOT_STICKY
    }

    private fun startTickingIfNeeded(postNotifications: Boolean = true) {
        if (tickerJob?.isActive == true) return
        tickerJob = serviceScope.launch {
            val nm = getSystemService(NotificationManager::class.java)
            while (isActive) {
                delay(1_000L)
                val current = TimerHub.timers.value
                if (current.isEmpty()) {
                    runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                    stopSelf()
                    break
                }

                val finishedNow = TimerHub.tickOneSecond()
                if (postNotifications) {
                    finishedNow.forEach { fireDoneAlert(it) }
                }

                val updated = TimerHub.timers.value
                if (postNotifications) {
                    runCatching {
                        nm?.notify(ONGOING_NOTIFICATION_ID, buildOngoingNotification(updated))
                    }
                }

                if (updated.all { it.isFinished }) {
                    // Keep alerts visible, release ongoing ticker
                    runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                    stopSelf()
                    break
                }
            }
        }
    }

    private fun buildOngoingNotification(timers: List<ActiveKitchenTimer>): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val active = timers.filterNot { it.isFinished }
        val summary = when (active.size) {
            0 -> "Kitchen timer finished!"
            1 -> "${active.first().label}: ${active.first().formattedTime()}"
            else -> "${active.size} active timers • Next: ${active.minBy { it.remainingSeconds }.let { "${it.label} (${it.formattedTime()})" }}"
        }

        return NotificationCompat.Builder(this, TimerHub.CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_chef_timer)
            .setContentTitle("Chef Aika Kitchen Timer")
            .setContentText(summary)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .build()
    }

    private fun fireDoneAlert(timer: ActiveKitchenTimer) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val openIntent = PendingIntent.getActivity(
            this,
            timer.id.hashCode(),
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val alert = NotificationCompat.Builder(this, TimerHub.CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_stat_chef_timer)
            .setContentTitle("Timer Done: ${timer.label}")
            .setContentText("Chef Aika says check your ${timer.label}!")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSound(soundUri)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        runCatching {
            nm.notify(timer.id.hashCode(), alert)
        }
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_SYNC = "com.chefai.app.ACTION_SYNC_TIMERS"
        private const val ONGOING_NOTIFICATION_ID = 4001
    }
}
