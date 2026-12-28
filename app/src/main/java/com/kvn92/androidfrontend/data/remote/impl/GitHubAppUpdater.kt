package com.kvn92.androidfrontend.data.remote.impl

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.core.content.FileProvider
import com.kvn92.androidfrontend.BuildConfig
import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.shizuku.ShizukuController
import com.kvn92.androidfrontend.core.system.AppStorageManager
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.remote.AppUpdater
import com.kvn92.androidfrontend.data.remote.ReleaseUpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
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
    private val shizukuController: ShizukuController? = null
) : AppUpdater {

    private val _flowState = MutableStateFlow<UpdateFlowState>(UpdateFlowState.Idle)
    val flowState: StateFlow<UpdateFlowState> = _flowState.asStateFlow()

    @Volatile
    private var lastCandidate: ParsedReleaseCandidate? = null

    @Volatile
    private var foregroundActivityStarter: ((Intent, Bundle?) -> Unit)? = null

    fun setForegroundActivityStarter(starter: ((Intent, Bundle?) -> Unit)?) {
        foregroundActivityStarter = starter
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
                val updatesDir = appStorageManager.defaultUpdatesDir()
                    ?: File(context.cacheDir, "updates").apply { mkdirs() }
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

                val canInstallSilently = shizukuController?.isOperational() == true
                if (canInstallSilently || canRequestPackageInstalls()) {
                    _flowState.value = UpdateFlowState.ReadyToInstall(targetFile.absolutePath, candidateVersion)
                } else {
                    _flowState.value = UpdateFlowState.NeedsInstallPermission(targetFile.absolutePath, candidateVersion)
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
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startOnPrimaryDisplay(intent)
        true
    }.getOrDefault(false)

    override suspend fun triggerInstall(localApkPath: String): Result<Unit> = runCatching {
        val versionName = lastCandidate?.info?.versionName ?: "update"
        val apkFile = File(localApkPath)
        require(apkFile.exists() && apkFile.length() > 0L) {
            "Downloaded APK file could not be found."
        }
        val installedSilently = shizukuController?.installStagedUpdateApkIfEnabled(localApkPath) == true
        if (installedSilently) {
            _flowState.value = UpdateFlowState.UpToDate(versionName)
            return@runCatching
        }
        if (!canRequestPackageInstalls()) {
            _flowState.value = UpdateFlowState.NeedsInstallPermission(localApkPath, versionName)
            error("Allow 'Install unknown apps' for Console Front-End, then tap Update again.")
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        withContext(Dispatchers.Main.immediate) {
            startOnPrimaryDisplay(installIntent)
        }
    }.onFailure { err ->
        if (_flowState.value !is UpdateFlowState.NeedsInstallPermission) {
            _flowState.value = UpdateFlowState.Error(
                err.message ?: "Could not start the Android installer."
            )
        }
    }

    private fun startOnPrimaryDisplay(intent: Intent) {
        val targetDisplayId = targetDisplayIdProvider()
        val optionsBundle = if (targetDisplayId != null) {
            runCatching {
                ActivityOptions.makeBasic().apply {
                    setLaunchDisplayId(targetDisplayId)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        setLaunchBounds(null)
                    }
                }.toBundle()
            }.getOrNull()
        } else {
            null
        }

        val starter = foregroundActivityStarter
        if (starter != null) {
            val startedViaActivity = runCatching {
                starter(intent, optionsBundle)
                true
            }.getOrDefault(false)
            if (startedViaActivity) return
        }

        if (optionsBundle != null) {
            val startedWithOptions = runCatching {
                context.startActivity(intent, optionsBundle)
                true
            }.getOrDefault(false)
            if (startedWithOptions) return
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
