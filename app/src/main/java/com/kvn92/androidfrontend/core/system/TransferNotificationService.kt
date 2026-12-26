package com.kvn92.androidfrontend.core.system

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.view.Display
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.kvn92.androidfrontend.ConsoleLauncherApp
import com.kvn92.androidfrontend.MainActivity
import com.kvn92.androidfrontend.R
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import kotlinx.coroutines.launch

/**
 * Quiet data-sync foreground service keeping RomM ROM downloads and bulk artwork scrapes
 * alive in the background with Pause/Cancel controls and a single completion summary.
 */
class TransferNotificationService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannels(this)
        val container = (application as? ConsoleLauncherApp)?.container
        if (container == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        when (intent?.action) {
            ACTION_PAUSE_DOWNLOADS -> {
                container.appScope.launch {
                    container.romDownloadQueueManager.pauseAll()
                    refreshOrStop(container)
                }
            }
            ACTION_CANCEL_DOWNLOADS -> {
                container.appScope.launch {
                    container.romDownloadQueueManager.cancelActiveAndQueued()
                    refreshOrStop(container)
                }
            }
            ACTION_CANCEL_SCRAPE -> {
                container.artworkScraper.cancelBulkQueue()
                refreshOrStop(container)
            }
            ACTION_STOP -> {
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            else -> refreshOrStop(container)
        }
        return START_NOT_STICKY
    }

    private fun refreshOrStop(container: com.kvn92.androidfrontend.core.di.AppContainer) {
        val queueItems = container.romDownloadQueueManager.queueItems.value
        val activeDownloads = queueItems.filter { it.status == DownloadQueueStatus.DOWNLOADING || it.status == DownloadQueueStatus.QUEUED }
        val scrape = container.artworkScraper.queueState.value

        val notification = when {
            activeDownloads.isNotEmpty() -> {
                val current = activeDownloads.firstOrNull { it.status == DownloadQueueStatus.DOWNLOADING } ?: activeDownloads.first()
                val progressKnown = current.totalBytes > 0L
                val pct = if (progressKnown) {
                    ((current.bytesDownloaded * 100L) / current.totalBytes).toInt().coerceIn(0, 100)
                } else {
                    0
                }
                val countSuffix = if (activeDownloads.size > 1) " (${activeDownloads.size} queued)" else ""
                buildProgressNotification(
                    title = "Downloading ${current.title}$countSuffix",
                    text = if (progressKnown) "$pct% complete" else "Preparing download...",
                    progress = pct,
                    indeterminate = !progressKnown,
                    includePauseDownloads = true,
                    includeCancelDownloads = true,
                    includeCancelScrape = false
                )
            }
            scrape.isRunning -> {
                val pct = (scrape.progressFraction * 100f).toInt().coerceIn(0, 100)
                buildProgressNotification(
                    title = "Fetching Game Artwork (${scrape.completed}/${scrape.total.coerceAtLeast(1)})",
                    text = scrape.currentTitle.ifBlank { scrape.statusMessage },
                    progress = pct,
                    indeterminate = scrape.total <= 0,
                    includePauseDownloads = false,
                    includeCancelDownloads = false,
                    includeCancelScrape = true
                )
            }
            else -> null
        }

        if (notification == null) {
            stopForegroundAndSelf()
            return
        }

        val started = runCatching {
            val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
            ServiceCompat.startForeground(this, PROGRESS_NOTIFICATION_ID, notification, serviceType)
            true
        }.getOrDefault(false)

        if (!started) {
            stopSelf()
        }
    }

    private fun buildProgressNotification(
        title: String,
        text: String,
        progress: Int,
        indeterminate: Boolean,
        includePauseDownloads: Boolean,
        includeCancelDownloads: Boolean,
        includeCancelScrape: Boolean
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
        val contentPi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_PROGRESS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(100, progress, indeterminate)

        if (includePauseDownloads) {
            builder.addAction(0, "Pause", serviceActionPendingIntent(ACTION_PAUSE_DOWNLOADS, 11))
        }
        if (includeCancelDownloads) {
            builder.addAction(0, "Cancel", serviceActionPendingIntent(ACTION_CANCEL_DOWNLOADS, 12))
        }
        if (includeCancelScrape) {
            builder.addAction(0, "Cancel", serviceActionPendingIntent(ACTION_CANCEL_SCRAPE, 13))
        }
        return builder.build()
    }

    private fun serviceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, TransferNotificationService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun stopForegroundAndSelf() {
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    companion object {
        const val CHANNEL_PROGRESS = "console_transfers_progress"
        const val CHANNEL_DONE = "console_transfers_done"
        const val PROGRESS_NOTIFICATION_ID = 4101
        const val DONE_NOTIFICATION_ID = 4102

        const val ACTION_START_OR_UPDATE = "com.kvn92.androidfrontend.action.TRANSFER_SYNC"
        const val ACTION_PAUSE_DOWNLOADS = "com.kvn92.androidfrontend.action.TRANSFER_PAUSE_DL"
        const val ACTION_CANCEL_DOWNLOADS = "com.kvn92.androidfrontend.action.TRANSFER_CANCEL_DL"
        const val ACTION_CANCEL_SCRAPE = "com.kvn92.androidfrontend.action.TRANSFER_CANCEL_SCRAPE"
        const val ACTION_STOP = "com.kvn92.androidfrontend.action.TRANSFER_STOP"

        fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val progressChannel = NotificationChannel(
                CHANNEL_PROGRESS,
                "Transfer Progress",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Quiet progress bars while downloading games or fetching artwork."
                setShowBadge(false)
            }
            val doneChannel = NotificationChannel(
                CHANNEL_DONE,
                "Transfer Complete",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Single summary notice when downloads or artwork fetches finish."
            }
            nm.createNotificationChannel(progressChannel)
            nm.createNotificationChannel(doneChannel)
        }

        fun hasPostPermission(context: Context): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }

        fun sync(context: Context) {
            runCatching {
                ensureChannels(context)
                val intent = Intent(context, TransferNotificationService::class.java).apply {
                    action = ACTION_START_OR_UPDATE
                }
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, TransferNotificationService::class.java))
            }
        }

        @SuppressLint("MissingPermission")
        fun postCompletionSummary(context: Context, title: String, body: String) {
            if (!hasPostPermission(context)) return
            runCatching {
                ensureChannels(context)
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                }
                val options = ActivityOptions.makeBasic()
                    .apply { setLaunchDisplayId(Display.DEFAULT_DISPLAY) }
                    .toBundle()
                val contentPi = PendingIntent.getActivity(
                    context,
                    1,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    options
                )
                val notification = NotificationCompat.Builder(context, CHANNEL_DONE)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setContentIntent(contentPi)
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .build()
                NotificationManagerCompat.from(context).notify(DONE_NOTIFICATION_ID, notification)
            }
        }
    }
}
