package com.kvn92.arcds.core.system

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.kvn92.arcds.data.model.AppStorageState
import com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

enum class AllFilesSettingsStep {
    PER_APP_ALL_FILES,
    GENERAL_ALL_FILES,
    APP_INFO
}

/**
 * Pure-Kotlin fallback policy for Android's All Files Access settings flow.
 * Detects OEM ROMs that flash and immediately close `ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`
 * without throwing an exception, advancing cleanly to the general All Files Access list and App Info.
 */
object AllFilesAccessFallbackPolicy {
    const val INSTANT_BOUNCE_THRESHOLD_MS: Long = 900L

    fun stepsForSdk(sdkInt: Int): List<AllFilesSettingsStep> = if (sdkInt >= 30) {
        listOf(
            AllFilesSettingsStep.PER_APP_ALL_FILES,
            AllFilesSettingsStep.GENERAL_ALL_FILES,
            AllFilesSettingsStep.APP_INFO
        )
    } else {
        listOf(AllFilesSettingsStep.APP_INFO)
    }

    fun nextStepAfterReturn(
        currentStep: AllFilesSettingsStep,
        sdkInt: Int,
        elapsedMs: Long,
        hasAllFilesAccess: Boolean
    ): AllFilesSettingsStep? {
        if (hasAllFilesAccess) return null
        if (elapsedMs < 0L || elapsedMs >= INSTANT_BOUNCE_THRESHOLD_MS) return null
        return nextStepAfterLaunchFailure(currentStep, sdkInt)
    }

    fun nextStepAfterLaunchFailure(
        currentStep: AllFilesSettingsStep,
        sdkInt: Int
    ): AllFilesSettingsStep? {
        val steps = stepsForSdk(sdkInt)
        val idx = steps.indexOf(currentStep)
        return if (idx >= 0 && idx + 1 < steps.size) steps[idx + 1] else null
    }
}

/**
 * Pure-Kotlin ES-DE folder and media layout constants under `/storage/emulated/0/ArcDS/`.
 * Zero Android imports so JVM unit tests run cleanly.
 */
object AppStorageLayout {
    const val ROOT_FOLDER_NAME = "ArcDS"
    const val LEGACY_ROOT_FOLDER_NAME = "ConsoleFrontEnd"
    const val LEGACY_ISSUES_LOG_NAME = "console_frontend_issues.log"
    const val ISSUES_LOG_NAME = "arcds_issues.log"

    const val SUBDIR_ROMS = "ROMs"
    const val SUBDIR_DOWNLOADED_MEDIA = "downloaded_media"
    const val SUBDIR_MUSIC = "music"
    const val SUBDIR_BACKUPS = "backups"
    const val SUBDIR_UPDATES = "updates"
    const val SUBDIR_LOGS = "logs"

    // ES-DE per-system media folders (`downloaded_media/<system>/<media_type>/<rom_stem>.<ext>`)
    const val ESDE_MEDIA_COVERS = "covers"
    const val ESDE_MEDIA_FANART = "fanart"
    const val ESDE_MEDIA_MARQUEES = "marquees"
    const val ESDE_MEDIA_SCREENSHOTS = "screenshots"
    const val ESDE_MEDIA_TITLESCREENS = "titlescreens"
    const val ESDE_MEDIA_3DBOXES = "3dboxes"
    const val ESDE_MEDIA_SPINES = "spines"
    const val ESDE_MEDIA_BACKCOVERS = "backcovers"
    const val ESDE_MEDIA_MIXIMAGES = "miximages"
    const val ESDE_MEDIA_PHYSICALMEDIA = "physicalmedia"
    const val ESDE_MEDIA_VIDEOS = "videos"
    const val ESDE_MEDIA_MANUALS = "manuals"
    const val ESDE_MEDIA_CUSTOM = "custom"

    const val NOMEDIA_FILE_NAME = ".nomedia"

    val allTopLevelSubdirs: List<String> = listOf(
        SUBDIR_ROMS,
        SUBDIR_DOWNLOADED_MEDIA,
        SUBDIR_MUSIC,
        SUBDIR_BACKUPS,
        SUBDIR_UPDATES,
        SUBDIR_LOGS
    )

    val esdePrecreatedSystemMediaDirs: List<String> = listOf(
        ESDE_MEDIA_COVERS,
        ESDE_MEDIA_FANART,
        ESDE_MEDIA_MARQUEES,
        ESDE_MEDIA_SCREENSHOTS,
        ESDE_MEDIA_3DBOXES,
        ESDE_MEDIA_SPINES,
        ESDE_MEDIA_VIDEOS,
        ESDE_MEDIA_MANUALS,
        ESDE_MEDIA_CUSTOM
    )

    // Strictly excludes `videos`, `manuals`, and `custom` so clearing image cache never deletes user media.
    val esdeClearableImageDirs: Set<String> = setOf(
        ESDE_MEDIA_COVERS,
        ESDE_MEDIA_FANART,
        ESDE_MEDIA_MARQUEES,
        ESDE_MEDIA_SCREENSHOTS,
        ESDE_MEDIA_TITLESCREENS,
        ESDE_MEDIA_3DBOXES,
        ESDE_MEDIA_SPINES,
        ESDE_MEDIA_BACKCOVERS,
        ESDE_MEDIA_MIXIMAGES,
        ESDE_MEDIA_PHYSICALMEDIA,
        "misc"
    )

    data class LegacyStorageMigrationReport(
        val renamedWholeFolder: Boolean = false,
        val mergedFilesOrDirs: Int = 0,
        val skippedExistingConflicts: Int = 0,
        val migratedIssuesLog: Boolean = false
    )

    fun normalizeLegacyPath(path: String): String {
        if (!path.contains(LEGACY_ROOT_FOLDER_NAME)) return path
        return path
            .replace("/$LEGACY_ROOT_FOLDER_NAME/", "/$ROOT_FOLDER_NAME/")
            .let { updated ->
                if (updated.endsWith("/$LEGACY_ROOT_FOLDER_NAME")) {
                    updated.removeSuffix("/$LEGACY_ROOT_FOLDER_NAME") + "/$ROOT_FOLDER_NAME"
                } else {
                    updated
                }
            }
            .replace("/$LEGACY_ISSUES_LOG_NAME", "/$ISSUES_LOG_NAME")
    }

    /**
     * Moves or non-destructively merges an existing `/ConsoleFrontEnd` directory tree into `/ArcDS`.
     * - If `/ArcDS` does not exist yet: atomically renames `/ConsoleFrontEnd` to `/ArcDS`.
     * - If both exist: merges missing subfolders and non-conflicting files into `/ArcDS`,
     *   renaming legacy `console_frontend_issues.log` -> `arcds_issues.log` if absent.
     */
    fun migrateLegacyRootDir(legacyRoot: File, targetRoot: File): LegacyStorageMigrationReport {
        if (!legacyRoot.exists() || !legacyRoot.isDirectory) {
            return LegacyStorageMigrationReport()
        }
        val legacyCanonical = runCatching { legacyRoot.canonicalPath }.getOrNull()
        val targetCanonical = runCatching { targetRoot.canonicalPath }.getOrNull()
        if (legacyCanonical != null && legacyCanonical == targetCanonical) {
            return LegacyStorageMigrationReport()
        }

        if (!targetRoot.exists()) {
            targetRoot.parentFile?.mkdirs()
            if (runCatching { legacyRoot.renameTo(targetRoot) }.getOrDefault(false)) {
                val migratedLog = migrateLegacyIssuesLog(File(targetRoot, SUBDIR_LOGS))
                return LegacyStorageMigrationReport(
                    renamedWholeFolder = true,
                    migratedIssuesLog = migratedLog
                )
            }
        }

        if (!targetRoot.exists() && !targetRoot.mkdirs()) {
            return LegacyStorageMigrationReport()
        }

        var merged = 0
        var conflicts = 0
        var migratedLog = false

        fun mergeDirectory(srcDir: File, dstDir: File, inLogsDir: Boolean) {
            if (!dstDir.exists() && !dstDir.mkdirs()) return
            val children = srcDir.listFiles() ?: return
            for (child in children) {
                val targetName = if (inLogsDir && child.name == LEGACY_ISSUES_LOG_NAME) {
                    ISSUES_LOG_NAME
                } else {
                    child.name
                }
                val dstChild = File(dstDir, targetName)
                if (child.isDirectory) {
                    if (!dstChild.exists()) {
                        if (runCatching { child.renameTo(dstChild) }.getOrDefault(false)) {
                            merged++
                            if (child.name == SUBDIR_LOGS && migrateLegacyIssuesLog(dstChild)) {
                                migratedLog = true
                            }
                            continue
                        }
                    }
                    mergeDirectory(child, dstChild, inLogsDir || child.name == SUBDIR_LOGS)
                    runCatching {
                        if (child.listFiles().isNullOrEmpty()) {
                            child.delete()
                        }
                    }
                } else {
                    if (!dstChild.exists()) {
                        val moved = runCatching { child.renameTo(dstChild) }.getOrDefault(false) || runCatching {
                            child.copyTo(dstChild, overwrite = false)
                            child.delete()
                            true
                        }.getOrDefault(false)
                        if (moved) {
                            merged++
                            if (inLogsDir && child.name == LEGACY_ISSUES_LOG_NAME) {
                                migratedLog = true
                            }
                        }
                    } else {
                        conflicts++
                    }
                }
            }
        }

        mergeDirectory(legacyRoot, targetRoot, inLogsDir = false)
        if (migrateLegacyIssuesLog(File(targetRoot, SUBDIR_LOGS))) {
            migratedLog = true
        }
        runCatching {
            if (legacyRoot.listFiles().isNullOrEmpty()) {
                legacyRoot.delete()
            }
        }
        return LegacyStorageMigrationReport(
            renamedWholeFolder = false,
            mergedFilesOrDirs = merged,
            skippedExistingConflicts = conflicts,
            migratedIssuesLog = migratedLog
        )
    }

    private fun migrateLegacyIssuesLog(logsDir: File): Boolean {
        if (!logsDir.exists() || !logsDir.isDirectory) return false
        val legacyLog = File(logsDir, LEGACY_ISSUES_LOG_NAME)
        val newLog = File(logsDir, ISSUES_LOG_NAME)
        if (!legacyLog.exists() || !legacyLog.isFile || newLog.exists()) return false
        return runCatching { legacyLog.renameTo(newLog) }.getOrDefault(false) || runCatching {
            legacyLog.copyTo(newLog, overwrite = false)
            legacyLog.delete()
            true
        }.getOrDefault(false)
    }
}

/**
 * Pure-Kotlin ES-DE system slug and media filename helper.
 * Preserves spaces, parentheses, hyphens, apostrophes, and `[!]` so filenames match ES-DE 1:1.
 */
object EsdeNaming {
    private val ILLEGAL_FS_CHARS = Regex("[/\\\\:*?\"<>|\\x00-\\x1F]+")
    private val NON_SLUG_CHARS = Regex("[^a-z0-9_-]+")

    fun systemFolderForConsoleId(consoleId: String): String {
        val cleaned = consoleId.trim().lowercase().removePrefix("romm_")
        return when (cleaned) {
            "3ds" -> "n3ds"
            "sms" -> "mastersystem"
            "sg1000" -> "sg-1000"
            else -> cleaned.replace(NON_SLUG_CHARS, "").ifBlank { "misc" }
        }
    }

    fun extractRomStem(romUri: String?, fallbackTitle: String): String {
        val rawFileName = when {
            romUri.isNullOrBlank() -> null
            romUri.startsWith("romm://") -> {
                val rest = romUri.removePrefix("romm://")
                val slash = rest.indexOf('/')
                if (slash in 1 until rest.lastIndex) {
                    decodeUrlSafe(rest.substring(slash + 1))
                } else {
                    null
                }
            }
            StorageUriUtils.isFileUri(romUri) -> StorageUriUtils.fileFromUriString(romUri)?.name
            StorageUriUtils.isContentUri(romUri) -> {
                val decoded = decodeUrlSafe(romUri).substringBefore('?').substringBefore('#')
                val afterSlash = decoded.substringAfterLast('/')
                afterSlash.substringAfterLast(':')
            }
            else -> romUri.substringAfterLast('/')
        }

        val candidate = rawFileName
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let(::stripExtension)
            ?.takeIf { it.isNotBlank() }
            ?: fallbackTitle.trim()

        val sanitized = candidate
            .replace(ILLEGAL_FS_CHARS, "_")
            .trim()
            .trimEnd('.', ' ')

        if (sanitized.isEmpty()) return "game"
        return if (sanitized.length <= 140) sanitized else sanitized.take(140).trimEnd('.', ' ')
    }

    fun mediaCacheKey(mediaType: String, esdeSystem: String, romStem: String): String =
        "esde:$mediaType:$esdeSystem:$romStem"

    fun customMediaCacheKey(mediaType: String, esdeSystem: String, romStem: String): String =
        "custom_esde:$mediaType:$esdeSystem:$romStem"

    private fun stripExtension(fileName: String): String {
        val lastDot = fileName.lastIndexOf('.')
        return if (lastDot > 0) fileName.substring(0, lastDot) else fileName
    }

    private fun decodeUrlSafe(value: String): String = runCatching {
        URLDecoder.decode(value, Charsets.UTF_8.name())
    }.getOrDefault(value)
}

/**
 * Pure-Kotlin URI helpers avoiding `#`, `?`, `%`, brackets, and spaces bugs in `file://` URIs.
 */
object StorageUriUtils {
    fun fileToUriString(file: File): String {
        val rawPath = file.toURI().rawPath
        val normalized = if (rawPath.startsWith('/')) rawPath else "/$rawPath"
        return "file://$normalized"
    }

    fun fileFromUriString(uriString: String?): File? {
        if (uriString.isNullOrBlank() || !uriString.startsWith("file://")) return null
        val decodedPath = runCatching {
            val parsed = URI(uriString)
            parsed.path?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: uriString.removePrefix("file://").substringBefore('?').substringBefore('#')
        if (decodedPath.isBlank()) return null
        val direct = File(decodedPath)
        if (!direct.exists() && decodedPath.contains("/${AppStorageLayout.LEGACY_ROOT_FOLDER_NAME}")) {
            val migrated = File(AppStorageLayout.normalizeLegacyPath(decodedPath))
            if (migrated.exists()) return migrated
        }
        return direct
    }

    fun normalizeLegacyFileUriIfNeeded(uriString: String?): String? {
        if (uriString.isNullOrBlank()) return uriString
        if (!isFileUri(uriString)) return uriString
        val direct = fileFromUriString(uriString) ?: return uriString
        return fileToUriString(direct)
    }

    fun isFileUri(uri: String?): Boolean =
        !uri.isNullOrBlank() && uri.startsWith("file://")

    fun isContentUri(uri: String?): Boolean =
        !uri.isNullOrBlank() && uri.startsWith("content://")

    fun resolveDirectFileFromSafTreeUri(
        uriString: String?,
        primaryExternalRootPath: String = "/storage/emulated/0",
        storageBasePath: String = "/storage"
    ): File? {
        if (uriString.isNullOrBlank()) return null
        if (!uriString.startsWith("content://com.android.externalstorage.documents/tree/")) return null
        val treePart = uriString
            .substringAfter("/tree/", missingDelimiterValue = "")
            .substringBefore("/document/")
            .substringBefore('?')
            .substringBefore('#')
        if (treePart.isBlank()) return null

        val decoded = runCatching {
            URLDecoder.decode(treePart, Charsets.UTF_8.name())
        }.getOrNull()?.trim() ?: return null
        val colonIdx = decoded.indexOf(':')
        if (colonIdx <= 0) return null

        val volumeId = decoded.substring(0, colonIdx)
        val rawRelative = decoded.substring(colonIdx + 1).trim('/')
        if (volumeId.contains('/') || volumeId.contains('\\') || volumeId == "." || volumeId == ".." || volumeId.contains("..")) {
            return null
        }
        val segments = if (rawRelative.isEmpty()) emptyList() else rawRelative.split('/')
        if (segments.any { it == ".." || it.contains('\\') }) return null

        val baseDir = if (volumeId.equals("primary", ignoreCase = true)) {
            File(primaryExternalRootPath)
        } else {
            File(File(storageBasePath), volumeId)
        }
        return if (rawRelative.isEmpty()) baseDir else File(baseDir, rawRelative)
    }

    fun resolveDirectFileFromSafDocumentUri(
        uriString: String?,
        primaryExternalRootPath: String = "/storage/emulated/0",
        storageBasePath: String = "/storage"
    ): File? {
        if (uriString.isNullOrBlank()) return null
        if (!uriString.startsWith("content://com.android.externalstorage.documents/")) return null
        val docPart = when {
            uriString.contains("/document/") -> uriString
                .substringAfterLast("/document/")
                .substringBefore('?')
                .substringBefore('#')
            uriString.contains("/tree/") -> uriString
                .substringAfter("/tree/")
                .substringBefore('?')
                .substringBefore('#')
            else -> ""
        }
        if (docPart.isBlank()) return null

        val decoded = runCatching {
            URLDecoder.decode(docPart, Charsets.UTF_8.name())
        }.getOrNull()?.trim() ?: return null
        val colonIdx = decoded.indexOf(':')
        if (colonIdx <= 0) return null

        val volumeId = decoded.substring(0, colonIdx)
        val rawRelative = decoded.substring(colonIdx + 1).trim('/')
        if (volumeId.contains('/') || volumeId.contains('\\') || volumeId == "." || volumeId == ".." || volumeId.contains("..")) {
            return null
        }
        val segments = if (rawRelative.isEmpty()) emptyList() else rawRelative.split('/')
        if (segments.any { it == ".." || it.contains('\\') }) return null

        val baseDir = if (volumeId.equals("primary", ignoreCase = true)) {
            File(primaryExternalRootPath)
        } else {
            File(File(storageBasePath), volumeId)
        }
        return if (rawRelative.isEmpty()) baseDir else File(baseDir, rawRelative)
    }

    enum class StorageVolumeKind {
        INTERNAL,
        REMOVABLE_SD,
        UNKNOWN
    }

    /**
     * Classifies a SAF tree/document URI or file:// URI into INTERNAL vs REMOVABLE_SD
     * so Settings strictly blocks selecting an SD card folder for Internal ROMs and vice versa.
     */
    fun classifyStorageVolume(uriString: String?): StorageVolumeKind {
        if (uriString.isNullOrBlank()) return StorageVolumeKind.UNKNOWN
        if (uriString.startsWith("content://com.android.externalstorage.documents/")) {
            val part = when {
                uriString.contains("/document/") -> uriString.substringAfterLast("/document/")
                uriString.contains("/tree/") -> uriString.substringAfter("/tree/")
                else -> ""
            }.substringBefore('?').substringBefore('#')
            if (part.isBlank()) return StorageVolumeKind.UNKNOWN
            val decoded = runCatching {
                URLDecoder.decode(part, Charsets.UTF_8.name())
            }.getOrDefault(part).trim()
            val volumeId = decoded.substringBefore(':', missingDelimiterValue = "").trim()
            if (volumeId.isBlank()) return StorageVolumeKind.UNKNOWN
            return when {
                volumeId.equals("primary", ignoreCase = true) ||
                    volumeId.equals("home", ignoreCase = true) -> StorageVolumeKind.INTERNAL
                else -> StorageVolumeKind.REMOVABLE_SD
            }
        }
        if (isFileUri(uriString)) {
            val path = fileFromUriString(uriString)?.path?.replace('\\', '/').orEmpty()
            return when {
                path.startsWith("/storage/emulated/") ||
                    path.startsWith("/sdcard/") ||
                    path == "/sdcard" ||
                    path.startsWith("/data/") -> StorageVolumeKind.INTERNAL
                path.startsWith("/storage/") -> {
                    val seg = path.removePrefix("/storage/").substringBefore('/')
                    if (seg.isNotBlank() && seg != "emulated" && seg != "self") {
                        StorageVolumeKind.REMOVABLE_SD
                    } else {
                        StorageVolumeKind.INTERNAL
                    }
                }
                else -> StorageVolumeKind.UNKNOWN
            }
        }
        return StorageVolumeKind.UNKNOWN
    }

    fun buildInitialDocumentUriForVolume(volumeId: String): String {
        val encoded = runCatching {
            URLEncoder.encode("$volumeId:", Charsets.UTF_8.name())
        }.getOrDefault("$volumeId%3A")
        return "content://com.android.externalstorage.documents/document/$encoded"
    }

    fun shortTreeLabel(uriString: String?): String {
        if (uriString.isNullOrBlank()) return ""
        val decoded = runCatching {
            URLDecoder.decode(uriString, Charsets.UTF_8.name())
        }.getOrDefault(uriString)
        val afterTree = decoded.substringAfter("/tree/", missingDelimiterValue = decoded)
            .substringBefore('?')
        val afterColon = afterTree.substringAfter(':', missingDelimiterValue = afterTree)
            .trim('/')
        return afterColon.ifBlank { afterTree.substringAfterLast('/').ifBlank { "Custom Folder" } }
    }

    fun friendlyFolderName(uriString: String?): String {
        val label = shortTreeLabel(uriString)
        return if (label.isBlank() || label.startsWith("content://") || label.startsWith("file://")) {
            "Selected Folder"
        } else {
            label
        }
    }
}

sealed interface ResolvedFolder {
    data class SafTree(val treeUri: String) : ResolvedFolder
    data class DirectDir(val dir: File) : ResolvedFolder
}

sealed interface ResolvedArtTarget {
    data class SafTree(val treeUri: String) : ResolvedArtTarget
    data class DirectDir(val dir: File) : ResolvedArtTarget
    data class AppPrivateFallback(val dir: File) : ResolvedArtTarget
}

data class RomScanRoot(
    val source: String,
    val folder: ResolvedFolder,
    val rawUri: String,
    val directSiblingMediaDirs: List<File> = emptyList()
)

/**
 * Owns creation, permission checking, and default-vs-custom resolution for `/storage/emulated/0/ArcDS/`
 * using ES-DE folder and media conventions.
 */
class AppStorageManager(
    private val context: Context,
    private val consoleCatalog: BuiltInConsoleCatalog
) {
    private val migrationLock = Any()

    private val _storageState = MutableStateFlow(
        AppStorageState(
            hasAllFilesAccess = false,
            isRootReady = false,
            displayRootPath = "/${AppStorageLayout.ROOT_FOLDER_NAME}",
            appRootAbsolutePath = "",
            defaultRomsDisplayPath = "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_ROMS}",
            defaultGameArtDisplayPath = "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_DOWNLOADED_MEDIA}",
            defaultMusicDisplayPath = "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_MUSIC}",
            defaultBackupsDisplayPath = "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_BACKUPS}",
            defaultLogsDisplayPath = "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}"
        )
    )
    val storageState: StateFlow<AppStorageState> = _storageState.asStateFlow()

    fun hasAllFilesAccess(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
    } else {
        runCatching {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    fun appRootDir(): File = File(
        Environment.getExternalStorageDirectory(),
        AppStorageLayout.ROOT_FOLDER_NAME
    )

    @Suppress("DEPRECATION")
    fun legacyAppRootDir(): File = File(
        Environment.getExternalStorageDirectory(),
        AppStorageLayout.LEGACY_ROOT_FOLDER_NAME
    )

    fun migrateLegacyStorageIfNeeded(): AppStorageLayout.LegacyStorageMigrationReport {
        if (!hasAllFilesAccess()) return AppStorageLayout.LegacyStorageMigrationReport()
        return synchronized(migrationLock) {
            runCatching {
                AppStorageLayout.migrateLegacyRootDir(legacyAppRootDir(), appRootDir())
            }.getOrDefault(AppStorageLayout.LegacyStorageMigrationReport())
        }
    }

    fun ensureAppFoldersCreated(): Boolean {
        if (!hasAllFilesAccess()) {
            _storageState.value = buildSnapshot(hasAccess = false, isReady = false)
            return false
        }

        migrateLegacyStorageIfNeeded()
        val root = appRootDir()
        val ok = runCatching {
            if (!root.exists()) root.mkdirs()
            AppStorageLayout.allTopLevelSubdirs.forEach { name ->
                val dir = File(root, name)
                if (!dir.exists()) dir.mkdirs()
            }

            val romsDir = File(root, AppStorageLayout.SUBDIR_ROMS)
            val mediaRootDir = File(root, AppStorageLayout.SUBDIR_DOWNLOADED_MEDIA)
            consoleCatalog.allSpecs().forEach { spec ->
                val esdeSystem = spec.esdeFolderName
                val sysRomDir = File(romsDir, esdeSystem)
                if (!sysRomDir.exists()) sysRomDir.mkdirs()
            }

            val nomedia = File(mediaRootDir, AppStorageLayout.NOMEDIA_FILE_NAME)
            if (!nomedia.exists()) {
                nomedia.createNewFile()
            }
            root.exists() && root.canWrite()
        }.getOrDefault(false)

        _storageState.value = buildSnapshot(hasAccess = true, isReady = ok)
        return ok
    }

    fun refreshState() {
        _storageState.value = buildSnapshot()
    }

    fun discoverSiblingMediaDirs(romRootDir: File): List<File> {
        val parent = romRootDir.parentFile
        val candidates = listOfNotNull(
            parent?.let { File(it, AppStorageLayout.SUBDIR_DOWNLOADED_MEDIA) },
            parent?.let { File(File(it, "ES-DE"), AppStorageLayout.SUBDIR_DOWNLOADED_MEDIA) },
            File(romRootDir, AppStorageLayout.SUBDIR_DOWNLOADED_MEDIA),
            File(romRootDir, "media")
        )
        val seen = HashSet<String>()
        return candidates.filter { dir ->
            dir.exists() && dir.isDirectory && seen.add(
                runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            )
        }
    }

    fun resolveFolderForUri(uriString: String): ResolvedFolder {
        if (StorageUriUtils.isFileUri(uriString)) {
            val file = StorageUriUtils.fileFromUriString(uriString)
            if (file != null) return ResolvedFolder.DirectDir(file)
        }
        if (hasAllFilesAccess()) {
            val direct = StorageUriUtils.resolveDirectFileFromSafTreeUri(uriString)
            if (direct != null) {
                if (direct.exists() && direct.isDirectory && direct.canRead()) {
                    return ResolvedFolder.DirectDir(direct)
                }
                if (direct.path.contains("/${AppStorageLayout.LEGACY_ROOT_FOLDER_NAME}")) {
                    val migrated = File(AppStorageLayout.normalizeLegacyPath(direct.path))
                    if (migrated.exists() && migrated.isDirectory && migrated.canRead()) {
                        return ResolvedFolder.DirectDir(migrated)
                    }
                }
            }
        }
        return ResolvedFolder.SafTree(uriString)
    }

    fun resolveAllScanRoots(
        primaryRomUri: String?,
        secondaryRomUri: String?
    ): List<RomScanRoot> {
        val roots = mutableListOf<RomScanRoot>()
        val seenKeys = HashSet<String>()

        fun canonicalKey(folder: ResolvedFolder, rawUri: String): String = when (folder) {
            is ResolvedFolder.DirectDir -> "dir:${runCatching { folder.dir.canonicalPath }.getOrDefault(folder.dir.absolutePath)}"
            is ResolvedFolder.SafTree -> "saf:$rawUri"
        }

        // Primary / Internal root
        val primaryFolder = if (!primaryRomUri.isNullOrBlank()) {
            resolveFolderForUri(primaryRomUri)
        } else {
            resolveEffectiveRomFolder(null)
        }
        if (primaryFolder != null) {
            val rawUri = when {
                !primaryRomUri.isNullOrBlank() -> primaryRomUri
                primaryFolder is ResolvedFolder.DirectDir -> StorageUriUtils.fileToUriString(primaryFolder.dir)
                else -> ""
            }
            val siblings = if (primaryFolder is ResolvedFolder.DirectDir) {
                discoverSiblingMediaDirs(primaryFolder.dir)
            } else {
                emptyList()
            }
            seenKeys.add(canonicalKey(primaryFolder, rawUri))
            roots.add(
                RomScanRoot(
                    source = com.kvn92.arcds.data.model.GameStorageSource.INTERNAL,
                    folder = primaryFolder,
                    rawUri = rawUri,
                    directSiblingMediaDirs = siblings
                )
            )
        }

        // Secondary / SD card root
        if (!secondaryRomUri.isNullOrBlank()) {
            val secondaryFolder = resolveFolderForUri(secondaryRomUri)
            val key = canonicalKey(secondaryFolder, secondaryRomUri)
            if (seenKeys.add(key)) {
                val siblings = if (secondaryFolder is ResolvedFolder.DirectDir) {
                    discoverSiblingMediaDirs(secondaryFolder.dir)
                } else {
                    emptyList()
                }
                roots.add(
                    RomScanRoot(
                        source = com.kvn92.arcds.data.model.GameStorageSource.SECONDARY,
                        folder = secondaryFolder,
                        rawUri = secondaryRomUri,
                        directSiblingMediaDirs = siblings
                    )
                )
            }
        }

        return roots
    }

    fun resolveDownloadTarget(
        primaryRomUri: String?,
        secondaryRomUri: String?,
        target: com.kvn92.arcds.data.model.RomDownloadTarget
    ): Pair<String, String>? {
        if (target == com.kvn92.arcds.data.model.RomDownloadTarget.SECONDARY_SD &&
            _storageState.value.hasRemovableSdCard &&
            !secondaryRomUri.isNullOrBlank()
        ) {
            val folder = resolveFolderForUri(secondaryRomUri)
            val resolvedUri = if (folder is ResolvedFolder.DirectDir && folder.dir.exists() && folder.dir.canWrite()) {
                StorageUriUtils.fileToUriString(folder.dir)
            } else {
                secondaryRomUri
            }
            return resolvedUri to com.kvn92.arcds.data.model.GameStorageSource.SECONDARY
        }
        val primaryUri = resolveEffectiveRomFolderUri(primaryRomUri) ?: return null
        return primaryUri to com.kvn92.arcds.data.model.GameStorageSource.INTERNAL
    }

    fun resolveEffectiveRomFolder(customRomUri: String?): ResolvedFolder? {
        if (!customRomUri.isNullOrBlank()) {
            return resolveFolderForUri(customRomUri)
        }
        if (hasAllFilesAccess() && ensureAppFoldersCreated()) {
            val romsDir = File(appRootDir(), AppStorageLayout.SUBDIR_ROMS)
            if (romsDir.exists() || romsDir.mkdirs()) {
                return ResolvedFolder.DirectDir(romsDir)
            }
        }
        return null
    }

    fun resolveEffectiveRomFolderUri(customRomUri: String?): String? {
        if (!customRomUri.isNullOrBlank()) return customRomUri
        return if (hasAllFilesAccess()) {
            StorageUriUtils.fileToUriString(File(appRootDir(), AppStorageLayout.SUBDIR_ROMS))
        } else {
            null
        }
    }

    fun resolveEffectiveGameArtTarget(
        customArtUri: String?,
        ensureDirs: Boolean = false
    ): ResolvedArtTarget {
        if (!customArtUri.isNullOrBlank()) {
            return ResolvedArtTarget.SafTree(customArtUri)
        }
        if (hasAllFilesAccess()) {
            val mediaDir = File(appRootDir(), AppStorageLayout.SUBDIR_DOWNLOADED_MEDIA)
            if (!ensureDirs || ensureAppFoldersCreated()) {
                return ResolvedArtTarget.DirectDir(mediaDir)
            }
        }
        return ResolvedArtTarget.AppPrivateFallback(File(context.applicationContext.filesDir, "artwork_cache"))
    }

    fun defaultMediaRootDir(): File? = defaultSubdir(AppStorageLayout.SUBDIR_DOWNLOADED_MEDIA)

    fun defaultMusicDir(): File? = defaultSubdir(AppStorageLayout.SUBDIR_MUSIC)

    fun defaultBackupsDir(): File? = defaultSubdir(AppStorageLayout.SUBDIR_BACKUPS)

    fun defaultUpdatesDir(): File? = defaultSubdir(AppStorageLayout.SUBDIR_UPDATES)

    fun defaultLogsDir(): File? = defaultSubdir(AppStorageLayout.SUBDIR_LOGS)

    fun buildAllFilesAccessIntent(step: AllFilesSettingsStep): Intent {
        val packageUri = Uri.fromParts("package", context.packageName, null)
        return when (step) {
            AllFilesSettingsStep.PER_APP_ALL_FILES -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, packageUri)
                } else {
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
                }
            }
            AllFilesSettingsStep.GENERAL_ALL_FILES -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                } else {
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
                }
            }
            AllFilesSettingsStep.APP_INFO -> {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
            }
        }
    }

    fun openAllFilesAccessSettings(): Boolean {
        for (step in AllFilesAccessFallbackPolicy.stepsForSdk(Build.VERSION.SDK_INT)) {
            val intent = buildAllFilesAccessIntent(step).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launched = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return true
        }
        return false
    }

    private fun defaultSubdir(name: String): File? {
        if (!hasAllFilesAccess()) return null
        val dir = File(appRootDir(), name)
        if (!dir.exists()) {
            runCatching { dir.mkdirs() }
        }
        return if (dir.exists() && dir.canWrite()) dir else null
    }

    fun detectPrimaryRemovableSdCardUuid(): String? = runCatching {
        val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager ?: return@runCatching null
        val mountedRemovable = sm.storageVolumes.firstOrNull { volume ->
            volume.isRemovable &&
                !volume.isPrimary &&
                volume.state == Environment.MEDIA_MOUNTED &&
                !volume.uuid.isNullOrBlank()
        }
        mountedRemovable?.uuid
    }.getOrNull()

    private fun buildSnapshot(
        hasAccess: Boolean = hasAllFilesAccess(),
        isReady: Boolean = runCatching {
            val root = appRootDir()
            hasAccess && root.exists() && root.canWrite()
        }.getOrDefault(false)
    ): AppStorageState {
        val absPath = runCatching { appRootDir().absolutePath }.getOrDefault("")
        val sdUuid = detectPrimaryRemovableSdCardUuid()
        return AppStorageState(
            hasAllFilesAccess = hasAccess,
            isRootReady = isReady,
            displayRootPath = "/${AppStorageLayout.ROOT_FOLDER_NAME}",
            appRootAbsolutePath = absPath,
            defaultRomsDisplayPath = "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_ROMS}",
            defaultGameArtDisplayPath = "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_DOWNLOADED_MEDIA}",
            defaultMusicDisplayPath = "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_MUSIC}",
            defaultBackupsDisplayPath = "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_BACKUPS}",
            defaultLogsDisplayPath = "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}",
            hasRemovableSdCard = !sdUuid.isNullOrBlank(),
            primarySdCardVolumeUuid = sdUuid
        )
    }
}
