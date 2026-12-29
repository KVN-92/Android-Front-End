package com.kvn92.androidfrontend.core.system

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.IntentCompat
import com.kvn92.androidfrontend.BuildConfig
import com.kvn92.androidfrontend.ConsoleLauncherApp
import com.kvn92.androidfrontend.MainActivity
import com.kvn92.androidfrontend.R
import java.io.File

/**
 * Pure-Kotlin helper describing the Android update notification copy and PackageInstaller
 * status handling so JVM tests can verify behavior without Android framework mocks.
 */
object AppUpdateInstallPolicy {
    enum class InstallerOutcome {
        PENDING_USER_ACTION,
        SUCCESS,
        USER_ABORTED,
        FAILURE
    }

    fun classifyInstallerStatus(status: Int): InstallerOutcome = when (status) {
        PackageInstaller.STATUS_PENDING_USER_ACTION -> InstallerOutcome.PENDING_USER_ACTION
        PackageInstaller.STATUS_SUCCESS -> InstallerOutcome.SUCCESS
        PackageInstaller.STATUS_FAILURE_ABORTED -> InstallerOutcome.USER_ABORTED
        else -> InstallerOutcome.FAILURE
    }

    fun formatUpdateReadyCopy(versionName: String): Pair<String, String> {
        val clean = versionName.trim().removePrefix("v").ifBlank { "latest" }
        return "Update Ready (v$clean)" to "Tap Update App to install ArcDS v$clean."
    }

    fun formatUpdateCompleteCopy(versionName: String): Pair<String, String> {
        val clean = versionName.trim().removePrefix("v").ifBlank { "latest" }
        return "ArcDS Updated" to "Updated to v$clean. Tap Open App to launch."
    }

    fun formatPermissionNeededCopy(versionName: String): Pair<String, String> {
        val clean = versionName.trim().removePrefix("v").ifBlank { "latest" }
        return "Allow App Updates (v$clean)" to "Enable 'Install unknown apps' to update ArcDS."
    }
}

/**
 * High-priority Android notification helper for self-update lifecycle events:
 * 1) "Update Ready" notification with an "Update App" action launching the Android installer.
 * 2) "ArcDS Updated" notification with an "Open App" action after installation finishes.
 */
object AppUpdateNotificationHelper {
    const val CHANNEL_APP_UPDATES = "console_app_updates"
    const val UPDATE_READY_NOTIFICATION_ID = 4201
    const val UPDATE_COMPLETE_NOTIFICATION_ID = 4202

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_APP_UPDATES,
            "App Updates",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Update prompts and completion notices for ArcDS updates."
            setShowBadge(true)
        }
        nm.createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission")
    fun postUpdateReadyNotification(
        context: Context,
        versionName: String,
        installIntent: Intent
    ) {
        if (!TransferNotificationService.hasPostPermission(context)) return
        runCatching {
            ensureChannel(context)
            val launchIntent = Intent(installIntent).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val contentPi = PendingIntent.getActivity(
                context,
                UPDATE_READY_NOTIFICATION_ID,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val (title, body) = AppUpdateInstallPolicy.formatUpdateReadyCopy(versionName)
            val notification = NotificationCompat.Builder(context, CHANNEL_APP_UPDATES)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(contentPi)
                .addAction(0, "Update App", contentPi)
                .setAutoCancel(true)
                .setOnlyAlertOnce(false)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .build()
            NotificationManagerCompat.from(context).notify(UPDATE_READY_NOTIFICATION_ID, notification)
        }
    }

    @SuppressLint("MissingPermission")
    fun postPermissionNeededNotification(
        context: Context,
        versionName: String,
        settingsIntent: Intent
    ) {
        if (!TransferNotificationService.hasPostPermission(context)) return
        runCatching {
            ensureChannel(context)
            val launchIntent = Intent(settingsIntent).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val contentPi = PendingIntent.getActivity(
                context,
                UPDATE_READY_NOTIFICATION_ID + 10,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val (title, body) = AppUpdateInstallPolicy.formatPermissionNeededCopy(versionName)
            val notification = NotificationCompat.Builder(context, CHANNEL_APP_UPDATES)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(contentPi)
                .addAction(0, "Allow Updates", contentPi)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .build()
            NotificationManagerCompat.from(context).notify(UPDATE_READY_NOTIFICATION_ID, notification)
        }
    }

    @SuppressLint("MissingPermission")
    fun postAppUpdatedOpenNotification(
        context: Context,
        versionName: String
    ) {
        cancelUpdateReadyNotification(context)
        if (!TransferNotificationService.hasPostPermission(context)) return
        runCatching {
            ensureChannel(context)
            val openIntent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                addCategory(Intent.CATEGORY_LAUNCHER)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val contentPi = PendingIntent.getActivity(
                context,
                UPDATE_COMPLETE_NOTIFICATION_ID,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val (title, body) = AppUpdateInstallPolicy.formatUpdateCompleteCopy(versionName)
            val notification = NotificationCompat.Builder(context, CHANNEL_APP_UPDATES)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(contentPi)
                .addAction(0, "Open App", contentPi)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .build()
            NotificationManagerCompat.from(context).notify(UPDATE_COMPLETE_NOTIFICATION_ID, notification)
        }
    }

    fun cancelUpdateReadyNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(UPDATE_READY_NOTIFICATION_ID)
        }
    }
}

/**
 * Receives `PackageInstaller.Session` commit results when the fallback session installer is used.
 * Displays the system "Update this app?" confirmation dialog immediately when in foreground and
 * posts high-priority Android notifications ("Update App" / "Open App") so prompts are never lost.
 */
class AppUpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        val versionName = intent.getStringExtra(EXTRA_VERSION_NAME) ?: BuildConfig.VERSION_NAME
        val container = (context.applicationContext as? ConsoleLauncherApp)?.container

        when (AppUpdateInstallPolicy.classifyInstallerStatus(status)) {
            AppUpdateInstallPolicy.InstallerOutcome.PENDING_USER_ACTION -> {
                val confirmIntent = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_INTENT,
                    Intent::class.java
                )
                if (confirmIntent != null) {
                    AppUpdateNotificationHelper.postUpdateReadyNotification(
                        context = context,
                        versionName = versionName,
                        installIntent = confirmIntent
                    )
                    val launched = container?.appUpdater?.launchInstallerConfirmationIntent(confirmIntent) ?: false
                    if (!launched) {
                        runCatching {
                            confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(confirmIntent)
                        }.onFailure { err ->
                            Log.w(TAG, "Direct PackageInstaller confirm launch failed; notification posted.", err)
                        }
                    }
                }
            }
            AppUpdateInstallPolicy.InstallerOutcome.SUCCESS -> {
                AppUpdateNotificationHelper.postAppUpdatedOpenNotification(
                    context = context,
                    versionName = versionName
                )
                container?.appUpdater?.onPackageInstallerSuccess(versionName)
            }
            AppUpdateInstallPolicy.InstallerOutcome.USER_ABORTED -> {
                Log.i(TAG, "User canceled app update install.")
            }
            AppUpdateInstallPolicy.InstallerOutcome.FAILURE -> {
                val detail = statusMessage.ifBlank { "Android installer rejected the update (status $status)." }
                Log.w(TAG, "PackageInstaller failure: $detail")
                container?.appUpdater?.onPackageInstallerFailure(detail)
            }
        }
    }

    companion object {
        private const val TAG = "AppUpdateInstallRx"
        const val EXTRA_VERSION_NAME = "com.kvn92.androidfrontend.extra.UPDATE_VERSION_NAME"
    }
}

/**
 * Triggered by Android immediately after Console Front-End finishes updating itself
 * (via PackageInstaller dialog, PackageInstaller.Session, or Shizuku silent install).
 * Cleans up staged update APKs and posts an "App Updated — Open App" Android notification.
 */
class AppUpdateCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        runCatching {
            val cacheUpdatesDir = File(context.cacheDir, "updates")
            cacheUpdatesDir.listFiles()?.forEach { runCatching { it.delete() } }
        }
        AppUpdateNotificationHelper.postAppUpdatedOpenNotification(
            context = context,
            versionName = BuildConfig.VERSION_NAME
        )
    }
}
