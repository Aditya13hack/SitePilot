package com.chanakya4code.sitepilot.mesh

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.chanakya4code.sitepilot.SitePilotApplication
import com.chanakya4code.sitepilot.MainActivity
import com.chanakya4code.sitepilot.ui.i18n.stringsFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Locale

class MeshForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var peerCountJob: Job? = null

    private val container by lazy {
        (application as SitePilotApplication).container
    }

    private val meshManager by lazy { container.meshManager }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            meshManager.stop()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        if (!PermissionHelper.hasMeshPermissions(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannel(this)
        val notification = buildNotification(peerCount = meshManager.peers.value.size)

        val startedForeground = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.isSuccess

        if (!startedForeground) {
            stopSelf()
            return START_NOT_STICKY
        }

        meshManager.start()
        observePeerCountForNotification()
        return START_STICKY
    }

    override fun onDestroy() {
        peerCountJob?.cancel()
        meshManager.stop()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun observePeerCountForNotification() {
        if (peerCountJob != null) return
        peerCountJob = serviceScope.launch {
            combine(
                meshManager.peers,
                container.identityPreferences.appLanguage
            ) { peers, lang -> peers.size to lang }.collectLatest { (count, _) ->
                val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.notify(NOTIFICATION_ID, buildNotification(count))
            }
        }
    }

    private fun buildNotification(peerCount: Int): Notification {
        val strings = stringsFor(container.identityPreferences.appLanguage.value)
        val openAppIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, MeshForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (peerCount == 0) {
            strings.notifScanning
        } else {
            String.format(Locale.US, strings.notifConnectedFmt, peerCount)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle(strings.notifTitle)
            .setContentText(contentText)
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, strings.notifPause, stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "sitepilot_mesh_channel"
        const val NOTIFICATION_ID = 4102
        const val ACTION_START = "com.chanakya4code.sitepilot.action.START_MESH"
        const val ACTION_STOP = "com.chanakya4code.sitepilot.action.STOP_MESH"

        fun ensureNotificationChannel(context: Context) {
            val strings = stringsFor(
                (context.applicationContext as SitePilotApplication).container.identityPreferences.appLanguage.value
            )
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    strings.notifChannelName,
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = strings.notifChannelDesc
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }

        fun startService(context: Context): Boolean {
            if (!PermissionHelper.hasMeshPermissions(context)) return false
            val intent = Intent(context, MeshForegroundService::class.java).apply {
                action = ACTION_START
            }
            return runCatching {
                context.startForegroundService(intent)
                true
            }.getOrDefault(false)
        }

        fun stopService(context: Context) {
            val intent = Intent(context, MeshForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
