package com.nabil.nexshart.transfer.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.nabil.nexshart.MainActivity
import com.nabil.nexshart.R
import com.nabil.nexshart.NexShaRTApplication
import com.nabil.nexshart.core.common.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground Service keeping active offline transfers and the local receiver
 * server reliable during backgrounding and screen sleep.
 */
class NexShaRTTransferService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var monitorJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as NexShaRTApplication
        val engine = app.container.transferEngine

        when (intent?.action) {
            ACTION_PAUSE_RESUME -> engine.togglePause()
            ACTION_CANCEL -> {
                engine.cancelActiveTransfer()
                // Keep the foreground service while the receiver is still listening.
                if (engine.isListening.value) return START_STICKY
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                engine.stopReceiverServer()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val initialNotif = buildNotification("NexShaRT Ready", "Listening offline for local peers", 0, false)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIF_ID,
                        initialNotif,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } else {
                    startForeground(NOTIF_ID, initialNotif)
                }
                observeEngine()
            }
        }
        return START_STICKY
    }

    private fun observeEngine() {
        monitorJob?.cancel()
        val app = application as NexShaRTApplication
        val engine = app.container.transferEngine
        val nm = getSystemService(NotificationManager::class.java)

        monitorJob = serviceScope.launch {
            engine.activeTransfer.collectLatest { state ->
                val notif = if (state == null) {
                    buildNotification(
                        getString(R.string.notif_title_idle),
                        "Port ${engine.activePort.value} • Local network only",
                        0,
                        false
                    )
                } else {
                    val speed = Formatters.formatSpeedMbps(state.currentSpeedBytesPerSec)
                    val title = when (state.status) {
                        "PAUSED" -> "${getString(R.string.notif_title_paused)}: ${state.fileName}"
                        "COMPLETED" -> "Verified: ${state.fileName}"
                        "FAILED" -> "Failed: ${state.fileName}"
                        else -> "${if (state.direction == "SEND") "Sending" else "Receiving"}: ${state.fileName}"
                    }
                    val detail = "${(state.progress * 100).toInt()}% • $speed • ${Formatters.formatBytes(state.bytesTransferred)}"
                    buildNotification(
                        title,
                        detail,
                        (state.progress * 100).toInt(),
                        state.status == "ACTIVE" || state.status == "PAUSED"
                    )
                }
                nm.notify(NOTIF_ID, notif)
            }
        }
    }

    private fun buildNotification(
        title: String,
        content: String,
        progress: Int,
        showTransferActions: Boolean
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, getString(R.string.notif_channel_id))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(content)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (showTransferActions) {
            builder.setProgress(100, progress, false)
            val pauseIntent = PendingIntent.getService(
                this,
                1,
                Intent(this, NexShaRTTransferService::class.java).apply { action = ACTION_PAUSE_RESUME },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val cancelIntent = PendingIntent.getService(
                this,
                2,
                Intent(this, NexShaRTTransferService::class.java).apply { action = ACTION_CANCEL },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, getString(R.string.action_pause), pauseIntent)
            builder.addAction(0, getString(R.string.action_cancel), cancelIntent)
        }
        return builder.build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                getString(R.string.notif_channel_id),
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    // Android 15+ limits dataSync services; not stopping here crashes the app.
    override fun onTimeout(startId: Int, fgsType: Int) {
        (application as NexShaRTApplication).container.transferEngine.stopReceiverServer()
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        monitorJob?.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIF_ID = 45889
        const val ACTION_START = "com.nabil.nexshart.ACTION_START"
        const val ACTION_PAUSE_RESUME = "com.nabil.nexshart.ACTION_PAUSE_RESUME"
        const val ACTION_CANCEL = "com.nabil.nexshart.ACTION_CANCEL"
        const val ACTION_STOP = "com.nabil.nexshart.ACTION_STOP"
    }
}
