package com.kvn92.androidfrontend.data.remote.impl

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Display
import androidx.core.content.FileProvider
import com.kvn92.androidfrontend.BuildConfig
import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.shizuku.ShizukuController
import com.kvn92.androidfrontend.core.system.AppStorageManager
import com.kvn92.androidfrontend.core.system.AppUpdateInstallReceiver
import com.kvn92.androidfrontend.core.system.AppUpdateNotificationHelper
import com.kvn92.androidfrontend.core.system.DeveloperTelemetryHub
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.remote.AppUpdater
import com.kvn92.androidfrontend.data.remote.ReleaseUpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class ParsedReleaseCandidate(
    val info: ReleaseUpdateInfo,
    val isPrerelease: Boolean,
    val sha256Url: String?
)

sealed interface UpdateFlowState {
    data object Idle : UpdateFlowState
    data object Checking : UpdateFlowState
    data class UpToDate(val checkedVersionName: String) : UpdateFlowState
    data class UpdateAvailable(val info: ReleaseUpdateInfo, val sha256Url: String?) : UpdateFlowState
    data class Downloading(val versionName: String, val progressFraction: Float) : UpdateFlowState
    data class Verifying(val versionName: String) : UpdateFlowState
    data class NeedsInstallPermission(val localApkPath: String, val versionName: String) : UpdateFlowState
    data class ReadyToInstall(val localApkPath: String, val versionName: String) : UpdateFlowState
    data class Error(val message: String) : UpdateFlowState
}

/**
 * Pure Kotlin throttle guard for 24-hour automatic update checks on launch.
 */
object GitHubUpdateSchedule {
    const val AUTO_CHECK_INTERVAL_MS: Long = 24L * 60L * 60L * 1000L

    fun shouldAutoCheck(
        autoCheckEnabled: Boolean,
        lastCheckEpochMs: Long,
        nowEpochMs: Long,
        minIntervalMs: Long = AUTO_CHECK_INTERVAL_MS
    ): Boolean {
        if (!autoCheckEnabled) return false
        if (lastCheckEpochMs <= 0L) return true
        val elapsed = nowEpochMs - lastCheckEpochMs
        return elapsed < 0L || elapsed >= minIntervalMs
    }
}

/**
 * Pure Kotlin GitHub Releases parser and SemVer/versionCode comparator.
 */
object GitHubReleaseParser {
    private val VERSION_CODE_REGEX = Regex("""\*\*Version Code:\*\*\s*`?(\d+)`?""")
    private val SEMVER_REGEX = Regex("""^v?(\d+)\.(\d+)\.(\d+)(?:-([0-9A-Za-z.]+))?$""")

    fun extractVersionCode(releaseBody: String?): Int? {
        if (releaseBody.isNullOrBlank()) return null
        return VERSION_CODE_REGEX.find(releaseBody)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    fun isRemoteVersionNewer(
        remoteVersionCode: Int?,
        remoteTagName: String,
        currentVersionCode: Int,
        currentVersionName: String
    ): Boolean {
        if (remoteVersionCode != null && currentVersionCode > 0 && remoteVersionCode != currentVersionCode) {
            return remoteVersionCode > currentVersionCode
        }
        return compareSemVer(remoteTagName, currentVersionName) > 0
    }

    fun compareSemVer(left: String, right: String): Int {
        val l = SEMVER_REGEX.matchEntire(left.trim()) ?: return left.compareTo(right)
        val r = SEMVER_REGEX.matchEntire(right.trim()) ?: return left.compareTo(right)

        for (group in 1..3) {
            val lNum = l.groupValues[group].toIntOrNull() ?: 0
            val rNum = r.groupValues[group].toIntOrNull() ?: 0
            if (lNum != rNum) return lNum.compareTo(rNum)
        }

        val lPre = l.groupValues[4]
        val rPre = r.groupValues[4]
        if (lPre.isEmpty() && rPre.isEmpty()) return 0
        if (lPre.isEmpty()) return 1 // Stable > pre-release
        if (rPre.isEmpty()) return -1

        val lParts = lPre.split('.')
        val rParts = rPre.split('.')
        val maxLen = maxOf(lParts.size, rParts.size)
        for (i in 0 until maxLen) {
            val lp = lParts.getOrNull(i) ?: return -1
            val rp = rParts.getOrNull(i) ?: return 1
            val ln = lp.toIntOrNull()
            val rn = rp.toIntOrNull()
            val cmp = when {
                ln != null && rn != null -> ln.compareTo(rn)
                ln != null -> -1
                rn != null -> 1
                else -> lp.compareTo(rp)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }

    @Suppress("UNCHECKED_CAST")
    fun parseLatestApplicableRelease(
        jsonArrayText: String,
        includePrereleases: Boolean,
        currentVersionCode: Int,
        currentVersionName: String
    ): ParsedReleaseCandidate? {
        val parsed = SimpleJson.parse(jsonArrayText) as? List<*> ?: return null
        var bestCandidate: ParsedReleaseCandidate? = null
        var bestRemoteVersionCode: Int? = null
        for (item in parsed) {
            val obj = item as? Map<String, Any?> ?: continue
            if (obj["draft"] == true) continue
            val isPrerelease = obj["prerelease"] == true
            if (!includePrereleases && isPrerelease) continue

            val tagName = (obj["tag_name"] as? String)?.trim().orEmpty()
            if (tagName.isEmpty()) continue
            val body = (obj["body"] as? String).orEmpty()
            val assets = obj["assets"] as? List<*> ?: continue

            var apkUrl: String? = null
            var sha256Url: String? = null
            for (assetItem in assets) {
                val asset = assetItem as? Map<String, Any?> ?: continue
                val name = (asset["name"] as? String).orEmpty()
                val url = (asset["browser_download_url"] as? String).orEmpty()
                if (url.isBlank()) continue
                when {
                    name.endsWith(".apk", ignoreCase = true) && apkUrl == null -> apkUrl = url
                    name.endsWith(".sha256", ignoreCase = true) && sha256Url == null -> sha256Url = url
                }
            }
            if (apkUrl == null) continue

            val remoteVersionCode = extractVersionCode(body)
            val isNewerThanCurrent = isRemoteVersionNewer(
                remoteVersionCode = remoteVersionCode,
                remoteTagName = tagName,
                currentVersionCode = currentVersionCode,
                currentVersionName = currentVersionName
            )
            if (!isNewerThanCurrent) continue

            val currentBest = bestCandidate
            val isNewerThanBest = currentBest == null || isRemoteVersionNewer(
                remoteVersionCode = remoteVersionCode,
                remoteTagName = tagName,
                currentVersionCode = bestRemoteVersionCode ?: 0,
                currentVersionName = currentBest.info.versionName
            )
            if (isNewerThanBest) {
                bestRemoteVersionCode = remoteVersionCode
                bestCandidate = ParsedReleaseCandidate(
                    info = ReleaseUpdateInfo(
                        versionCode = remoteVersionCode ?: (currentVersionCode + 1),
                        versionName = tagName.removePrefix("v"),
                        releaseNotesMarkdown = body,
                        apkDownloadUrl = apkUrl
                    ),
                    isPrerelease = isPrerelease,
                    sha256Url = sha256Url
                )
            }
        }
        return bestCandidate
    }
}

/**
 * GitHub Releases self-updater targeting `KVN-92/Android-Front-End`, supporting
 * pre-release opt-in, live download progress, SHA-256 verification, and `FileProvider` install.
 */
class GitHubAppUpdater(
    private val context: Context,
    private val httpClient: OkHttpClient,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val appStorageManager: AppStorageManager,
    private val targetDisplayIdProvider: () -> Int? = { null },
    private val shizukuController: ShizukuController? = null,
    private val telemetryHub: DeveloperTelemetryHub? = null
) : AppUpdater {

    private val _flowState = MutableStateFlow<UpdateFlowState>(UpdateFlowState.Idle)
    val flowState: StateFlow<UpdateFlowState> = _flowState.asStateFlow()

    @Volatile
    private var lastCandidate: ParsedReleaseCandidate? = null

    @Volatile
    private var foregroundActivityStarter: ((Intent, Bundle?) -> Unit)? = null

    @Volatile
    private var secondaryActivityStarter: ((Intent, Bundle?) -> Unit)? = null

    fun setForegroundActivityStarter(starter: ((Intent, Bundle?) -> Unit)?) {
        foregroundActivityStarter = starter
    }

    fun setSecondaryActivityStarter(starter: ((Intent, Bundle?) -> Unit)?) {
        secondaryActivityStarter = starter
    }

    fun refreshPermissionState() {
        val current = _flowState.value
        if (current is UpdateFlowState.NeedsInstallPermission && canRequestPackageInstalls()) {
            val staged = File(current.localApkPath)
            if (staged.exists() && staged.length() > 0L) {
                _flowState.value = UpdateFlowState.ReadyToInstall(staged.absolutePath, current.versionName)
                runCatching {
                    val installIntent = buildActionViewInstallIntent(ensureCacheStagedApk(staged))
                    AppUpdateNotificationHelper.postUpdateReadyNotification(context, current.versionName, installIntent)
                }
            }
        }
    }

    fun launchInstallerConfirmationIntent(confirmIntent: Intent): Boolean = runCatching {
        startInteractiveIntent(confirmIntent)
        true
    }.getOrDefault(false)

    fun onPackageInstallerSuccess(versionName: String) {
        _flowState.value = UpdateFlowState.UpToDate(versionName)
    }

    fun onPackageInstallerFailure(message: String) {
        _flowState.value = UpdateFlowState.Error(message)
    }

    override suspend fun checkForUpdate(currentVersionCode: Int): Result<ReleaseUpdateInfo?> =
        withContext(Dispatchers.IO) {
            _flowState.value = UpdateFlowState.Checking
            runCatching {
                val includePrereleases = true
                val request = Request.Builder()
                    .url(RELEASES_API_URL)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()

                val jsonText = httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("GitHub update check failed (HTTP ${response.code}).")
                    }
                    response.body?.string().orEmpty()
                }

                preferencesDataSource.setLastUpdateCheckEpochMs(System.currentTimeMillis())

                val candidate = GitHubReleaseParser.parseLatestApplicableRelease(
                    jsonArrayText = jsonText,
                    includePrereleases = includePrereleases,
                    currentVersionCode = currentVersionCode,
                    currentVersionName = BuildConfig.VERSION_NAME
                )
                lastCandidate = candidate
                if (candidate == null) {
                    _flowState.value = UpdateFlowState.UpToDate(BuildConfig.VERSION_NAME)
                    null
                } else {
                    _flowState.value = UpdateFlowState.UpdateAvailable(
                        info = candidate.info,
                        sha256Url = candidate.sha256Url
                    )
                    candidate.info
                }
            }.onFailure { err ->
                _flowState.value = UpdateFlowState.Error(
                    err.message ?: "Could not check for updates."
                )
            }
        }

    /**
     * Silent startup update check throttled to once every 24 hours.
     * Does not flash an Error state if offline; only promotes `_flowState` to
     * `UpdateAvailable` when a newer release is found.
     */
    suspend fun checkForUpdateSilentlyIfDue(
        currentVersionCode: Int,
        autoCheckEnabled: Boolean,
        lastCheckEpochMs: Long,
        minIntervalMs: Long = GitHubUpdateSchedule.AUTO_CHECK_INTERVAL_MS
    ): ReleaseUpdateInfo? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!GitHubUpdateSchedule.shouldAutoCheck(autoCheckEnabled, lastCheckEpochMs, now, minIntervalMs)) {
            return@withContext null
        }
        val activeState = _flowState.value
        if (activeState is UpdateFlowState.Checking ||
            activeState is UpdateFlowState.Downloading ||
            activeState is UpdateFlowState.Verifying ||
            activeState is UpdateFlowState.UpdateAvailable ||
            activeState is UpdateFlowState.ReadyToInstall
        ) {
            return@withContext null
        }
        runCatching {
            val includePrereleases = true
            val request = Request.Builder()
                .url(RELEASES_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()

            val jsonText = httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                response.body?.string().orEmpty()
            }

            preferencesDataSource.setLastUpdateCheckEpochMs(System.currentTimeMillis())

            val candidate = GitHubReleaseParser.parseLatestApplicableRelease(
                jsonArrayText = jsonText,
                includePrereleases = includePrereleases,
                currentVersionCode = currentVersionCode,
                currentVersionName = BuildConfig.VERSION_NAME
            )
            lastCandidate = candidate
            if (candidate != null) {
                _flowState.value = UpdateFlowState.UpdateAvailable(
                    info = candidate.info,
                    sha256Url = candidate.sha256Url
                )
                candidate.info
            } else {
                null
            }
        }.getOrNull()
    }

    override suspend fun downloadUpdateApk(downloadUrl: String): Result<String> =
        withContext(Dispatchers.IO) {
            val candidateVersion = lastCandidate?.info?.versionName ?: "update"
            val sha256Url = lastCandidate?.sha256Url
            _flowState.value = UpdateFlowState.Downloading(candidateVersion, 0f)

            runCatching {
                // Always stage the installable APK in app-private internal cache (`cacheDir/updates`)
                // so FileProvider serves a direct file descriptor without external FUSE/storage quirks,
                // while remaining in the path whitelist for Shizuku silent installs too.
                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                updatesDir.listFiles()?.forEach { runCatching { it.delete() } }
                val targetFile = File(updatesDir, "ConsoleFrontEnd-update.apk")

                val request = Request.Builder()
                    .url(downloadUrl)
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("APK download failed (HTTP ${response.code}).")
                    }
                    val body = response.body ?: error("Downloaded APK response was empty.")
                    val totalBytes = body.contentLength()
                    body.byteStream().use { input ->
                        FileOutputStream(targetFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var copied = 0L
                            var lastReported = -1
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                copied += read
                                if (totalBytes > 0L) {
                                    val pct = ((copied * 100L) / totalBytes).toInt()
                                    if (pct != lastReported) {
                                        lastReported = pct
                                        _flowState.value = UpdateFlowState.Downloading(
                                            versionName = candidateVersion,
                                            progressFraction = (copied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                        )
                                    }
                                }
                            }
                            output.flush()
                        }
                    }
                }

                if (!sha256Url.isNullOrBlank()) {
                    _flowState.value = UpdateFlowState.Verifying(candidateVersion)
                    val expectedHash = fetchExpectedSha256(sha256Url)
                    val actualHash = computeFileSha256(targetFile)
                    if (!expectedHash.equals(actualHash, ignoreCase = true)) {
                        targetFile.delete()
                        error("Update file checksum did not match. Download was removed for safety.")
                    }
                }

                if (!isValidApkArchive(targetFile)) {
                    targetFile.delete()
                    error("Downloaded file was not a valid Android APK package.")
                }

                val hasInstallPermission = canRequestPackageInstalls()
                val canInstallSilently = shizukuController?.isOperational() == true
                if (hasInstallPermission || canInstallSilently) {
                    _flowState.value = UpdateFlowState.ReadyToInstall(targetFile.absolutePath, candidateVersion)
                    if (hasInstallPermission) {
                        runCatching {
                            val installIntent = buildActionViewInstallIntent(targetFile)
                            AppUpdateNotificationHelper.postUpdateReadyNotification(
                                context = context,
                                versionName = candidateVersion,
                                installIntent = installIntent
                            )
                        }
                    }
                } else {
                    _flowState.value = UpdateFlowState.NeedsInstallPermission(targetFile.absolutePath, candidateVersion)
                    AppUpdateNotificationHelper.postPermissionNeededNotification(
                        context = context,
                        versionName = candidateVersion,
                        settingsIntent = buildUnknownAppSourcesIntent()
                    )
                }
                targetFile.absolutePath
            }.onFailure { err ->
                _flowState.value = UpdateFlowState.Error(
                    err.message ?: "Could not download the update APK."
                )
            }
        }

    fun canRequestPackageInstalls(): Boolean = runCatching {
        context.packageManager.canRequestPackageInstalls()
    }.getOrDefault(false)

    fun openUnknownAppSourcesSettings(): Boolean = runCatching {
        startInteractiveIntent(buildUnknownAppSourcesIntent())
        true
    }.getOrDefault(false)

    override suspend fun triggerInstall(localApkPath: String): Result<Unit> = runCatching {
        val versionName = lastCandidate?.info?.versionName
            ?: (_flowState.value as? UpdateFlowState.ReadyToInstall)?.versionName
            ?: (_flowState.value as? UpdateFlowState.NeedsInstallPermission)?.versionName
            ?: "update"
        val rawApkFile = File(localApkPath)
        require(rawApkFile.exists() && rawApkFile.length() > 0L) {
            "Downloaded APK file could not be found."
        }
        val stagedApkFile = withContext(Dispatchers.IO) {
            ensureCacheStagedApk(rawApkFile)
        }
        val installedSilently = shizukuController?.installStagedUpdateApkIfEnabled(stagedApkFile.absolutePath) == true
        if (installedSilently) {
            AppUpdateNotificationHelper.postAppUpdatedOpenNotification(context, versionName)
            _flowState.value = UpdateFlowState.UpToDate(versionName)
            return@runCatching
        }
        if (!canRequestPackageInstalls()) {
            _flowState.value = UpdateFlowState.NeedsInstallPermission(stagedApkFile.absolutePath, versionName)
            AppUpdateNotificationHelper.postPermissionNeededNotification(
                context = context,
                versionName = versionName,
                settingsIntent = buildUnknownAppSourcesIntent()
            )
            error("Allow 'Install unknown apps' for ArcDS, then tap Install again.")
        }

        val installIntent = buildActionViewInstallIntent(stagedApkFile)
        AppUpdateNotificationHelper.postUpdateReadyNotification(
            context = context,
            versionName = versionName,
            installIntent = installIntent
        )

        val hasActionViewHandler = queryIntentActivitiesCompat(installIntent).isNotEmpty()
        var actionViewErr: String? = null
        val launchedViaActionView = if (hasActionViewHandler) {
            withContext(Dispatchers.Main.immediate) {
                runCatching {
                    startInteractiveIntent(installIntent)
                    true
                }.onFailure { err ->
                    actionViewErr = "${err.javaClass.simpleName}: ${err.message}"
                }.getOrDefault(false)
            }
        } else {
            actionViewErr = "no_action_view_handler"
            false
        }
        telemetryHub?.traceLaunchIntent(
            kind = "APP_UPDATE_APK",
            targetTitle = "ArcDS $versionName",
            packageName = context.packageName,
            action = installIntent.action,
            component = installIntent.component?.flattenToShortString(),
            uriScheme = installIntent.data?.scheme,
            uriSummary = installIntent.dataString,
            flagsHex = "0x${Integer.toHexString(installIntent.flags)}",
            extrasKeys = installIntent.extras?.keySet()?.toList().orEmpty(),
            targetDisplayId = targetDisplayIdProvider(),
            launchPath = if (launchedViaActionView) "ACTION_VIEW_APK" else "PackageInstallerSession_Fallback",
            succeeded = launchedViaActionView,
            errorDetail = actionViewErr
        )

        if (!launchedViaActionView) {
            withContext(Dispatchers.IO) {
                commitPackageInstallerSession(stagedApkFile, versionName)
            }
        }
    }.onFailure { err ->
        if (_flowState.value !is UpdateFlowState.NeedsInstallPermission) {
            _flowState.value = UpdateFlowState.Error(
                err.message ?: "Could not start the Android installer."
            )
        }
    }

    private fun buildUnknownAppSourcesIntent(): Intent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun ensureCacheStagedApk(source: File): File {
        val cacheUpdatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val canonicalSource = runCatching { source.canonicalPath }.getOrDefault(source.absolutePath)
        val canonicalCacheDir = runCatching { cacheUpdatesDir.canonicalPath }.getOrDefault(cacheUpdatesDir.absolutePath)
        if (canonicalSource.startsWith(canonicalCacheDir)) {
            return source
        }
        val target = File(cacheUpdatesDir, "ConsoleFrontEnd-update.apk")
        source.inputStream().use { input ->
            FileOutputStream(target).use { output ->
                input.copyTo(output, bufferSize = 32 * 1024)
                output.flush()
            }
        }
        return target
    }

    private fun isValidApkArchive(file: File): Boolean = runCatching {
        if (!file.exists() || file.length() < 1024L) return@runCatching false
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageArchiveInfo(
                file.absolutePath,
                PackageManager.PackageInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
        }
        info != null
    }.getOrDefault(true)

    private fun buildActionViewInstallIntent(apkFile: File): Intent {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            clipData = ClipData.newRawUri(apkFile.name, apkUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            putExtra(Intent.EXTRA_INSTALLER_PACKAGE_NAME, context.packageName)
        }
        // Explicitly grant URI read access to all resolved package installer handlers so
        // InstallStaging -> PackageInstallerActivity trampolines never drop read permission.
        for (resolved in queryIntentActivitiesCompat(intent)) {
            val pkg = resolved.activityInfo?.packageName ?: continue
            runCatching {
                context.grantUriPermission(pkg, apkUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        return intent
    }

    private fun queryIntentActivitiesCompat(intent: Intent) = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
    }.getOrDefault(emptyList())

    private fun commitPackageInstallerSession(apkFile: File, versionName: String) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apkFile.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        val session = installer.openSession(sessionId)
        try {
            session.openWrite("update.apk", 0L, apkFile.length()).use { out ->
                apkFile.inputStream().use { input ->
                    input.copyTo(out, bufferSize = 32 * 1024)
                }
                session.fsync(out)
            }
            val callbackIntent = Intent(context, AppUpdateInstallReceiver::class.java).apply {
                putExtra(AppUpdateInstallReceiver.EXTRA_VERSION_NAME, versionName)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val pendingIntent = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)
            session.commit(pendingIntent.intentSender)
        } catch (t: Throwable) {
            runCatching { session.abandon() }
            throw t
        } finally {
            runCatching { session.close() }
        }
    }

    private fun startInteractiveIntent(intent: Intent) {
        // When MainActivity is already in the foreground on the primary display, do NOT attach
        // ActivityOptions (setLaunchDisplayId / setLaunchBounds) because translucent system dialogs
        // like PackageInstallerActivity can be suppressed or dismissed on Android 14/15 OEM ROMs.
        val primaryStarter = foregroundActivityStarter
        if (primaryStarter != null) {
            val started = runCatching {
                primaryStarter(intent, null)
                true
            }.getOrDefault(false)
            if (started) return
        }

        // If the user triggered Install from CompanionActivity (Screen 2), route onto the primary
        // display cleanly (without setLaunchBounds) using that foreground Activity so BAL never blocks it.
        val secondaryStarter = secondaryActivityStarter
        if (secondaryStarter != null) {
            val targetDisplayId = targetDisplayIdProvider() ?: Display.DEFAULT_DISPLAY
            val displayOptions = runCatching {
                ActivityOptions.makeBasic().apply {
                    setLaunchDisplayId(targetDisplayId)
                }.toBundle()
            }.getOrNull()
            val started = runCatching {
                secondaryStarter(intent, displayOptions)
                true
            }.getOrDefault(false)
            if (started) return
            val startedPlain = runCatching {
                secondaryStarter(intent, null)
                true
            }.getOrDefault(false)
            if (startedPlain) return
        }

        context.startActivity(intent)
    }

    private fun fetchExpectedSha256(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        return httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("Could not download checksum file (HTTP ${response.code}).")
            }
            val text = response.body?.string().orEmpty().trim()
            val token = text.split(Regex("\\s+")).firstOrNull().orEmpty()
            require(token.length == 64 && token.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
                "Checksum file format was invalid."
            }
            token
        }
    }

    private fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val RELEASES_API_URL =
            "https://api.github.com/repos/KVN-92/Android-Front-End/releases?per_page=30"
        private const val USER_AGENT = "ConsoleFrontEnd-Android"
    }
}
