package com.kvn92.androidfrontend.data.remote

/**
 * Pass 2 contract for GitHub Releases self-updating and post-update CHANGELOG.md display.
 * Intentionally interface-only in Pass 1 with no fake or hardcoded implementations.
 */
interface AppUpdater {
    suspend fun checkForUpdate(currentVersionCode: Int): Result<ReleaseUpdateInfo?>
    suspend fun downloadUpdateApk(downloadUrl: String): Result<String>
    suspend fun triggerInstall(localApkPath: String): Result<Unit>
}

data class ReleaseUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val releaseNotesMarkdown: String,
    val apkDownloadUrl: String
)
