package com.sunloader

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
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.sunloader.core.DownloadHub
import com.sunloader.core.NativeBridge
import com.sunloader.core.Phase
import com.sunloader.core.Storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

/** Serviço em primeiro plano: o download continua com a tela apagada ou o app fechado. */
class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val nm by lazy { ContextCompat.getSystemService(this, NotificationManager::class.java)!! }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> start(intent.getStringExtra(EXTRA_URL).orEmpty())
            ACTION_CANCEL -> if (job?.isActive == true) NativeBridge.cancel() else stopSelf()
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun start(url: String) {
        createChannel()
        // Obrigatório logo após startForegroundService().
        ServiceCompat.startForeground(this, ONGOING_ID, ongoing(0, 0, ""), foregroundType())
        if (job?.isActive == true) return

        job = scope.launch {
            val wake = ContextCompat.getSystemService(this@DownloadService, PowerManager::class.java)!!
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SunLoader:download")
            wake.acquire(WAKE_TIMEOUT_MS)
            val result = try {
                val tmp = File(cacheDir, "dl").apply { mkdirs() }
                val path = NativeBridge.download(url, tmp.absolutePath) { d, t, n ->
                    DownloadHub.set(Phase.Working(d, t, n))
                    nm.notify(ONGOING_ID, ongoing(d, t, n))
                }
                Phase.Done(Storage.saveToDownloads(this@DownloadService, File(path)))
            } catch (e: Throwable) {
                Phase.Failed(e.message ?: "Erro desconhecido.")
            } finally {
                if (wake.isHeld) wake.release()
            }
            DownloadHub.set(result)
            ServiceCompat.stopForeground(this@DownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            nm.notify(DONE_ID, finished(result))
            stopSelf()
        }
    }

    private fun foregroundType() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Downloads", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this, 0, packageManager.getLaunchIntentForPackage(packageName),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun ongoing(done: Int, total: Int, name: String): Notification {
        val cancel = PendingIntent.getService(
            this, 1, Intent(this, DownloadService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(if (total > 1) "Baixando $done/$total" else "Baixando música")
            .setContentText(name.ifEmpty { "Preparando…" })
            .setProgress(total, done, total <= 1)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp())
            .addAction(0, "Cancelar", cancel)
            .build()
    }

    private fun finished(phase: Phase): Notification {
        val text = when (phase) {
            is Phase.Done -> "Salvo em ${phase.where}"
            is Phase.Failed -> phase.message
            else -> ""
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(if (phase is Phase.Done) "Download concluído" else "Download não concluído")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(openApp())
            .build()
    }

    override fun onDestroy() {
        if (job?.isActive == true) NativeBridge.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val ACTION_START = "com.sunloader.START"
        private const val ACTION_CANCEL = "com.sunloader.CANCEL"
        private const val EXTRA_URL = "url"
        private const val CHANNEL = "downloads"
        private const val ONGOING_ID = 1
        private const val DONE_ID = 2
        private const val WAKE_TIMEOUT_MS = 2 * 60 * 60 * 1000L

        fun start(context: Context, url: String) = ContextCompat.startForegroundService(
            context,
            Intent(context, DownloadService::class.java).setAction(ACTION_START).putExtra(EXTRA_URL, url),
        )
    }
}
