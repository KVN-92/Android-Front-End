package com.kvn92.arcds.core.cache

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.kvn92.arcds.core.system.AppStorageLayout
import com.kvn92.arcds.core.system.AppStorageManager
import com.kvn92.arcds.core.system.ResolvedArtTarget
import com.kvn92.arcds.core.system.StorageUriUtils
import com.kvn92.arcds.data.local.LauncherPreferencesDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

data class ArtworkCacheStats(
    val fileCount: Int,
    val totalBytes: Long
) {
    fun formatLabel(): String {
        if (fileCount <= 0) return "0 cached"
        val mb = totalBytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            "$fileCount cached (%.1f MB)".format(mb)
        } else {
            val kb = (totalBytes / 1024L).coerceAtLeast(1L)
            "$fileCount cached ($kb KB)"
        }
    }
}

/**
 * Pure-Kotlin mapper turning cache keys into ES-DE `<system>/<media_type>/<rom_stem>.<ext>` paths
 * inside `/ArcDS/downloaded_media/` (or a custom SAF `downloaded_media` folder).
 */
object ArtworkKeyMapper {
    data class MappedArtworkSlot(
        val relativeDirSegments: List<String>,
        val baseName: String,
        val isCustom: Boolean
    )

    val SUPPORTED_EXTENSIONS: List<String> = listOf("png", "jpg", "jpeg", "webp", "gif", "img")
    private val UNSAFE_CHARS_REGEX = Regex("[^A-Za-z0-9._-]+")
    private val ILLEGAL_FS_CHARS = Regex("[/\\\\:*?\"<>|\\x00-\\x1F]+")
    private val MULTI_UNDERSCORE_REGEX = Regex("_+")

    fun map(cacheKey: String): MappedArtworkSlot {
        if (cacheKey.startsWith("esde:")) {
            val parts = cacheKey.split(':', limit = 4)
            if (parts.size == 4) {
                val mediaType = sanitizeSegment(parts[1]).lowercase()
                val esdeSystem = sanitizeSegment(parts[2]).lowercase()
                val romStem = sanitizeEsdeFileName(parts[3])
                return MappedArtworkSlot(
                    relativeDirSegments = listOf(esdeSystem, mediaType),
                    baseName = romStem,
                    isCustom = mediaType == AppStorageLayout.ESDE_MEDIA_CUSTOM
                )
            }
        }
        if (cacheKey.startsWith("custom_esde:")) {
            val parts = cacheKey.split(':', limit = 4)
            if (parts.size == 4) {
                val mediaType = sanitizeSegment(parts[1]).lowercase()
                val esdeSystem = sanitizeSegment(parts[2]).lowercase()
                val romStem = sanitizeEsdeFileName(parts[3])
                return MappedArtworkSlot(
                    relativeDirSegments = listOf(esdeSystem, AppStorageLayout.ESDE_MEDIA_CUSTOM),
                    baseName = "custom_${mediaType}_$romStem",
                    isCustom = true
                )
            }
        }

        return when {
            cacheKey.startsWith("custom_box:") -> MappedArtworkSlot(
                relativeDirSegments = listOf(AppStorageLayout.ESDE_MEDIA_CUSTOM),
                baseName = "custom_box_${sanitizeSegment(cacheKey.removePrefix("custom_box:"))}",
                isCustom = true
            )
            cacheKey.startsWith("custom_hero:") -> MappedArtworkSlot(
                relativeDirSegments = listOf(AppStorageLayout.ESDE_MEDIA_CUSTOM),
                baseName = "custom_hero_${sanitizeSegment(cacheKey.removePrefix("custom_hero:"))}",
                isCustom = true
            )
            cacheKey.startsWith("custom_logo:") -> MappedArtworkSlot(
                relativeDirSegments = listOf(AppStorageLayout.ESDE_MEDIA_CUSTOM),
                baseName = "custom_logo_${sanitizeSegment(cacheKey.removePrefix("custom_logo:"))}",
                isCustom = true
            )
            cacheKey.startsWith("custom_wallpaper:") -> MappedArtworkSlot(
                relativeDirSegments = listOf(AppStorageLayout.ESDE_MEDIA_CUSTOM),
                baseName = "custom_wallpaper_${sanitizeSegment(cacheKey.removePrefix("custom_wallpaper:"))}",
                isCustom = true
            )
            cacheKey.startsWith(ArtworkDiskCache.CUSTOM_KEY_PREFIX) -> MappedArtworkSlot(
                relativeDirSegments = listOf(AppStorageLayout.ESDE_MEDIA_CUSTOM),
                baseName = "custom_${sanitizeSegment(cacheKey.removePrefix(ArtworkDiskCache.CUSTOM_KEY_PREFIX))}",
                isCustom = true
            )
            cacheKey.startsWith("box:") -> MappedArtworkSlot(
                relativeDirSegments = listOf("misc", AppStorageLayout.ESDE_MEDIA_COVERS),
                baseName = sanitizeSegment(cacheKey.removePrefix("box:")),
                isCustom = false
            )
            cacheKey.startsWith("hero:") -> MappedArtworkSlot(
                relativeDirSegments = listOf("misc", AppStorageLayout.ESDE_MEDIA_FANART),
                baseName = sanitizeSegment(cacheKey.removePrefix("hero:")),
                isCustom = false
            )
            cacheKey.startsWith("logo:") -> MappedArtworkSlot(
                relativeDirSegments = listOf("misc", AppStorageLayout.ESDE_MEDIA_MARQUEES),
                baseName = sanitizeSegment(cacheKey.removePrefix("logo:")),
                isCustom = false
            )
            cacheKey.startsWith("snap:") -> MappedArtworkSlot(
                relativeDirSegments = listOf("misc", AppStorageLayout.ESDE_MEDIA_SCREENSHOTS),
                baseName = sanitizeSegment(cacheKey.removePrefix("snap:")),
                isCustom = false
            )
            else -> MappedArtworkSlot(
                relativeDirSegments = listOf("misc"),
                baseName = sha256Hex(cacheKey),
                isCustom = false
            )
        }
    }

    fun sanitizeEsdeFileName(raw: String): String {
        val cleaned = raw
            .replace(ILLEGAL_FS_CHARS, "_")
            .trim()
            .trimEnd('.', ' ')
        if (cleaned.isEmpty()) return sha256Hex(raw).take(16)
        return if (cleaned.length <= 140) cleaned else cleaned.take(140).trimEnd('.', ' ')
    }

    fun sanitizeSegment(raw: String): String {
        val replaced = raw
            .replace(UNSAFE_CHARS_REGEX, "_")
            .replace(MULTI_UNDERSCORE_REGEX, "_")
            .trim('_', '.')
        if (replaced.isEmpty()) {
            return sha256Hex(raw).take(16)
        }
        return if (replaced.length <= 96) {
            replaced
        } else {
            val suffix = sha256Hex(raw).take(8)
            "${replaced.take(87)}_$suffix"
        }
    }

    fun detectImageExtension(bytes: ByteArray): String {
        if (bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
        ) {
            return "png"
        }
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        ) {
            return "jpg"
        }
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) {
            return "webp"
        }
        if (bytes.size >= 6 &&
            bytes[0] == 'G'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == '8'.code.toByte()
        ) {
            return "gif"
        }
        return "png"
    }

    fun mimeTypeForExtension(ext: String): String = when (ext.lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        else -> "image/png"
    }

    val SUPPORTED_VIDEO_EXTENSIONS: List<String> = listOf("mp4", "webm", "m4v", "mkv")

    fun detectVideoExtension(remoteUrl: String, contentType: String?, headerBytes: ByteArray): String {
        val ct = contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        when {
            ct == "video/webm" -> return "webm"
            ct == "video/x-matroska" -> return "mkv"
            ct == "video/mp4" || ct == "video/x-m4v" -> return "mp4"
        }
        if (headerBytes.size >= 4 &&
            headerBytes[0] == 0x1A.toByte() &&
            headerBytes[1] == 0x45.toByte() &&
            headerBytes[2] == 0xDF.toByte() &&
            headerBytes[3] == 0xA3.toByte()
        ) {
            val urlExt = remoteUrl.substringBefore('#').substringBefore('?').substringAfterLast('.', "").lowercase()
            return if (urlExt == "mkv") "mkv" else "webm"
        }
        if (headerBytes.size >= 8 &&
            headerBytes[4] == 'f'.code.toByte() &&
            headerBytes[5] == 't'.code.toByte() &&
            headerBytes[6] == 'y'.code.toByte() &&
            headerBytes[7] == 'p'.code.toByte()
        ) {
            return "mp4"
        }
        val pathExt = remoteUrl.substringBefore('#').substringBefore('?').substringAfterLast('.', "").lowercase()
        return if (pathExt in SUPPORTED_VIDEO_EXTENSIONS) pathExt else "mp4"
    }

    fun videoMimeTypeForExtension(ext: String): String = when (ext.lowercase()) {
        "webm" -> "video/webm"
        "mkv" -> "video/x-matroska"
        "m4v" -> "video/x-m4v"
        else -> "video/mp4"
    }

    fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

/**
 * Offline artwork store saving readable images in the ES-DE structure:
 * `downloaded_media/<esde_system>/<media_type>/<rom_stem>.<ext>`
 * Supports default `/ArcDS/downloaded_media/`, custom SAF `downloaded_media` overrides,
 * and app-private `filesDir/artwork_cache/` fallback before storage access is granted.
 */
class ArtworkDiskCache(
    context: Context,
    private val storageManager: AppStorageManager,
    private val preferencesDataSource: LauncherPreferencesDataSource
) {
    private val appContext = context.applicationContext
    private val legacyPrivateDir = File(appContext.filesDir, "artwork_cache")
    private val safUriIndex = ConcurrentHashMap<String, String>()
    private val safFolderListingCache = ConcurrentHashMap<String, Map<String, String>>()

    @Volatile
    private var cachedCustomArtFolderUri: String? = null

    fun setCustomArtworkFolderUri(uri: String?) {
        val normalized = uri?.takeIf { it.isNotBlank() }
        if (normalized != cachedCustomArtFolderUri) {
            cachedCustomArtFolderUri = normalized
            invalidateSafIndex()
        }
    }

    fun invalidateSafIndex() {
        safUriIndex.clear()
        safFolderListingCache.clear()
    }

    suspend fun resolveCurrentCustomUri(): String? {
        val uri = preferencesDataSource.preferencesFlow.first().artworkFolderUri?.takeIf { it.isNotBlank() }
        setCustomArtworkFolderUri(uri)
        return uri
    }

    /**
     * Checks ES-DE media folders in priority order (e.g. `covers`, `3dboxes`, `miximages`)
     * for pre-existing artwork matching `romStem` so existing ES-DE media is reused automatically.
     */
    fun findExistingEsdeArtwork(
        esdeSystem: String,
        mediaTypes: List<String>,
        romStem: String,
        extraMediaRoots: List<File> = emptyList()
    ): String? {
        val safeSystem = ArtworkKeyMapper.sanitizeSegment(esdeSystem).lowercase()
        val safeStem = ArtworkKeyMapper.sanitizeEsdeFileName(romStem)
        val stemLower = safeStem.lowercase()
        val target = storageManager.resolveEffectiveGameArtTarget(cachedCustomArtFolderUri)

        for (rawMediaType in mediaTypes) {
            val mediaType = ArtworkKeyMapper.sanitizeSegment(rawMediaType).lowercase()
            val slot = ArtworkKeyMapper.MappedArtworkSlot(
                relativeDirSegments = listOf(safeSystem, mediaType),
                baseName = safeStem,
                isCustom = mediaType == AppStorageLayout.ESDE_MEDIA_CUSTOM
            )
            val hit = when (target) {
                is ResolvedArtTarget.SafTree -> {
                    val listing = getSafFolderIndex(target.treeUri, safeSystem, mediaType)
                    listing[stemLower]
                }
                is ResolvedArtTarget.DirectDir -> findInFileDir(target.dir, slot, caseInsensitive = true)
                    ?.let { StorageUriUtils.fileToUriString(it) }
                is ResolvedArtTarget.AppPrivateFallback -> findInFileDir(target.dir, slot, caseInsensitive = true)
                    ?.let { StorageUriUtils.fileToUriString(it) }
            }
            if (hit != null) return hit

            for (extraDir in extraMediaRoots) {
                val extraHit = findInFileDir(extraDir, slot, caseInsensitive = true)
                    ?.let { StorageUriUtils.fileToUriString(it) }
                if (extraHit != null) return extraHit
            }
        }
        return null
    }

    /**
     * Checks ES-DE `videos/` folders for local gameplay video snaps matching `romStem`
     * across `.mp4`, `.webm`, `.m4v`, and `.mkv` (case-insensitive fallback).
     */
    fun findExistingEsdeVideo(
        esdeSystem: String,
        romStem: String,
        extraMediaRoots: List<File> = emptyList()
    ): String? {
        val safeSystem = ArtworkKeyMapper.sanitizeSegment(esdeSystem).lowercase()
        val safeStem = ArtworkKeyMapper.sanitizeEsdeFileName(romStem)
        if (safeSystem.isBlank() || safeStem.isBlank()) return null
        val stemLower = safeStem.lowercase()
        val videoExts = listOf("mp4", "webm", "m4v", "mkv")
        val target = storageManager.resolveEffectiveGameArtTarget(cachedCustomArtFolderUri)

        fun matchVideoInDir(root: File): File? {
            val dir = File(File(root, safeSystem), AppStorageLayout.ESDE_MEDIA_VIDEOS)
            if (!dir.isDirectory) return null
            for (ext in videoExts) {
                val exact = File(dir, "$safeStem.$ext")
                if (exact.isFile && exact.length() > 0L) return exact
            }
            val children = dir.listFiles() ?: return null
            return children.firstOrNull { file ->
                if (!file.isFile || file.length() <= 0L) return@firstOrNull false
                val name = file.name
                val dot = name.lastIndexOf('.')
                if (dot <= 0) return@firstOrNull false
                val base = name.substring(0, dot).lowercase()
                val ext = name.substring(dot + 1).lowercase()
                base == stemLower && ext in videoExts
            }
        }

        val primaryHit = when (target) {
            is ResolvedArtTarget.SafTree -> {
                val listing = getSafFolderIndex(target.treeUri, safeSystem, AppStorageLayout.ESDE_MEDIA_VIDEOS)
                listing[stemLower]
            }
            is ResolvedArtTarget.DirectDir -> matchVideoInDir(target.dir)?.let { StorageUriUtils.fileToUriString(it) }
            is ResolvedArtTarget.AppPrivateFallback -> matchVideoInDir(target.dir)?.let { StorageUriUtils.fileToUriString(it) }
        }
        if (primaryHit != null) return primaryHit

        for (extraDir in extraMediaRoots) {
            val extraHit = matchVideoInDir(extraDir)?.let { StorageUriUtils.fileToUriString(it) }
            if (extraHit != null) return extraHit
        }
        return null
    }

    fun getCachedUri(cacheKey: String): String? {
        val slot = ArtworkKeyMapper.map(cacheKey)
        val target = storageManager.resolveEffectiveGameArtTarget(cachedCustomArtFolderUri)
        when (target) {
            is ResolvedArtTarget.SafTree -> {
                safUriIndex[cacheKey]?.takeIf { it.isNotBlank() }?.let { return it }
                findInSafTree(target.treeUri, slot)?.let { found ->
                    safUriIndex[cacheKey] = found
                    return found
                }
            }
            is ResolvedArtTarget.DirectDir -> {
                findInFileDir(target.dir, slot, caseInsensitive = true)
                    ?.let { return StorageUriUtils.fileToUriString(it) }
            }
            is ResolvedArtTarget.AppPrivateFallback -> {
                findInFileDir(target.dir, slot, caseInsensitive = true)
                    ?.let { return StorageUriUtils.fileToUriString(it) }
            }
        }
        // Seamless compatibility with legacy hashed cache files.
        val legacy = legacyFileForKey(cacheKey)
        return if (legacy.exists() && legacy.length() > 0L) {
            StorageUriUtils.fileToUriString(legacy)
        } else {
            null
        }
    }

    suspend fun putBytes(cacheKey: String, bytes: ByteArray): String = withContext(Dispatchers.IO) {
        val slot = ArtworkKeyMapper.map(cacheKey)
        val ext = ArtworkKeyMapper.detectImageExtension(bytes)
        val fileName = "${slot.baseName}.$ext"
        val customUri = resolveCurrentCustomUri()
        val target = storageManager.resolveEffectiveGameArtTarget(customUri, ensureDirs = true)

        if (target is ResolvedArtTarget.SafTree) {
            val safResult = writeToSafTree(target.treeUri, slot, fileName, ext, bytes)
            if (safResult != null) {
                safUriIndex[cacheKey] = safResult
                safFolderListingCache.remove(safFolderCacheKey(target.treeUri, slot.relativeDirSegments))
                return@withContext safResult
            }
        }

        val fallbackDir = when (target) {
            is ResolvedArtTarget.DirectDir -> target.dir
            is ResolvedArtTarget.AppPrivateFallback -> target.dir
            is ResolvedArtTarget.SafTree -> {
                if (storageManager.hasAllFilesAccess() && storageManager.ensureAppFoldersCreated()) {
                    File(storageManager.appRootDir(), AppStorageLayout.SUBDIR_DOWNLOADED_MEDIA)
                } else {
                    legacyPrivateDir
                }
            }
        }
        writeToFileDir(fallbackDir, slot, fileName, bytes)
    }

    suspend fun importFromStream(
        cacheKey: String,
        input: InputStream,
        maxBytes: Long = DEFAULT_MAX_IMPORT_BYTES
    ): String = withContext(Dispatchers.IO) {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                error("Selected image exceeds the ${maxBytes / (1024 * 1024)} MB safety limit.")
            }
            out.write(buffer, 0, read)
        }
        val bytes = out.toByteArray()
        if (bytes.isEmpty()) {
            error("Selected image file was empty.")
        }
        putBytes(cacheKey, bytes)
    }

    suspend fun deleteKey(cacheKey: String): Boolean = withContext(Dispatchers.IO) {
        val slot = ArtworkKeyMapper.map(cacheKey)
        var deleted = false
        val customUri = resolveCurrentCustomUri()
        val target = storageManager.resolveEffectiveGameArtTarget(customUri)
        when (target) {
            is ResolvedArtTarget.SafTree -> {
                deleted = deleteFromSafTree(target.treeUri, slot) || deleted
                safFolderListingCache.remove(safFolderCacheKey(target.treeUri, slot.relativeDirSegments))
            }
            is ResolvedArtTarget.DirectDir -> {
                deleted = deleteFromFileDir(target.dir, slot) || deleted
            }
            is ResolvedArtTarget.AppPrivateFallback -> {
                deleted = deleteFromFileDir(target.dir, slot) || deleted
            }
        }
        safUriIndex.remove(cacheKey)
        val legacy = legacyFileForKey(cacheKey)
        if (legacy.exists()) {
            deleted = legacy.delete() || deleted
        }
        deleted
    }

    suspend fun putVideoStream(
        esdeSystem: String,
        romStem: String,
        input: InputStream,
        remoteUrl: String,
        contentType: String? = null,
        maxBytes: Long = DEFAULT_MAX_VIDEO_BYTES
    ): String = withContext(Dispatchers.IO) {
        val safeSystem = ArtworkKeyMapper.sanitizeSegment(esdeSystem).lowercase()
        val safeStem = ArtworkKeyMapper.sanitizeEsdeFileName(romStem)
        if (safeSystem.isBlank() || safeStem.isBlank()) {
            error("Invalid ES-DE video path for $romStem.")
        }
        val ct = contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        if (ct.startsWith("text/html") || ct.startsWith("application/xhtml")) {
            error("Video URL returned HTML instead of a playable video stream.")
        }
        val header = ByteArray(64)
        var headerLen = 0
        while (headerLen < header.size) {
            val read = input.read(header, headerLen, header.size - headerLen)
            if (read <= 0) break
            headerLen += read
        }
        if (headerLen <= 0) {
            error("Video preview stream was empty.")
        }
        val headerSlice = if (headerLen == header.size) header else header.copyOf(headerLen)
        val headerProbe = headerSlice.decodeToString(0, minOf(headerSlice.size, 32)).trimStart().lowercase()
        if (headerProbe.startsWith("<!doctype html") || headerProbe.startsWith("<html")) {
            error("Video payload started with HTML markup.")
        }
        val ext = ArtworkKeyMapper.detectVideoExtension(remoteUrl, contentType, headerSlice)
        val fileName = "$safeStem.$ext"
        val segments = listOf(safeSystem, AppStorageLayout.ESDE_MEDIA_VIDEOS)
        val customUri = resolveCurrentCustomUri()
        val target = storageManager.resolveEffectiveGameArtTarget(customUri, ensureDirs = true)

        if (target is ResolvedArtTarget.SafTree) {
            val safResult = writeVideoStreamToSafTree(
                treeUriString = target.treeUri,
                segments = segments,
                baseName = safeStem,
                fileName = fileName,
                ext = ext,
                header = headerSlice,
                input = input,
                maxBytes = maxBytes
            )
            if (safResult != null) {
                safFolderListingCache.remove(safFolderCacheKey(target.treeUri, segments))
                return@withContext safResult
            }
        }

        val fallbackDir = when (target) {
            is ResolvedArtTarget.DirectDir -> target.dir
            is ResolvedArtTarget.AppPrivateFallback -> target.dir
            is ResolvedArtTarget.SafTree -> {
                if (storageManager.hasAllFilesAccess() && storageManager.ensureAppFoldersCreated()) {
                    File(storageManager.appRootDir(), AppStorageLayout.SUBDIR_DOWNLOADED_MEDIA)
                } else {
                    legacyPrivateDir
                }
            }
        }
        writeVideoStreamToFileDir(
            rootDir = fallbackDir,
            segments = segments,
            baseName = safeStem,
            fileName = fileName,
            header = headerSlice,
            input = input,
            maxBytes = maxBytes
        )
    }

    suspend fun deleteEsdeVideo(esdeSystem: String, romStem: String): Boolean = withContext(Dispatchers.IO) {
        val safeSystem = ArtworkKeyMapper.sanitizeSegment(esdeSystem).lowercase()
        val safeStem = ArtworkKeyMapper.sanitizeEsdeFileName(romStem)
        if (safeSystem.isBlank() || safeStem.isBlank()) return@withContext false
        val segments = listOf(safeSystem, AppStorageLayout.ESDE_MEDIA_VIDEOS)
        var deleted = false
        val customUri = resolveCurrentCustomUri()
        val target = storageManager.resolveEffectiveGameArtTarget(customUri)
        when (target) {
            is ResolvedArtTarget.SafTree -> {
                val targetDir = resolveSafDir(target.treeUri, segments, create = false)
                if (targetDir != null) {
                    val children = targetDir.listFiles()
                    ArtworkKeyMapper.SUPPORTED_VIDEO_EXTENSIONS.forEach { ext ->
                        val targetName = "$safeStem.$ext"
                        children.firstOrNull { it.isFile && it.name.equals(targetName, ignoreCase = true) }?.let {
                            if (runCatching { it.delete() }.getOrDefault(false)) deleted = true
                        }
                    }
                    safFolderListingCache.remove(safFolderCacheKey(target.treeUri, segments))
                }
            }
            is ResolvedArtTarget.DirectDir -> {
                deleted = deleteVideoFromFileDir(target.dir, segments, safeStem) || deleted
            }
            is ResolvedArtTarget.AppPrivateFallback -> {
                deleted = deleteVideoFromFileDir(target.dir, segments, safeStem) || deleted
            }
        }
        deleted
    }

    /**
     * Deletes only scraped artwork image files inside recognized ES-DE image folders.
     * NEVER deletes `videos/`, `manuals/`, `custom/`, `custom_*`, or `.nomedia`.
     */
    suspend fun clear(includeCustom: Boolean = false) = withContext(Dispatchers.IO) {
        val customUri = resolveCurrentCustomUri()
        val target = storageManager.resolveEffectiveGameArtTarget(customUri)
        when (target) {
            is ResolvedArtTarget.SafTree -> clearSafTree(target.treeUri, includeCustom)
            is ResolvedArtTarget.DirectDir -> clearFileRoot(target.dir, includeCustom)
            is ResolvedArtTarget.AppPrivateFallback -> clearFileRoot(target.dir, includeCustom)
        }
        invalidateSafIndex()
        if (legacyPrivateDir.exists()) {
            clearFileRoot(legacyPrivateDir, includeCustom)
        }
    }

    /**
     * Counts cached artwork image files (excludes `.nomedia`, `.tmp`, `videos/`, and `manuals/`).
     */
    suspend fun stats(): ArtworkCacheStats = withContext(Dispatchers.IO) {
        val customUri = resolveCurrentCustomUri()
        val target = storageManager.resolveEffectiveGameArtTarget(customUri)
        val primaryStats = when (target) {
            is ResolvedArtTarget.SafTree -> computeSafStats(target.treeUri)
            is ResolvedArtTarget.DirectDir -> computeFileStats(target.dir)
            is ResolvedArtTarget.AppPrivateFallback -> computeFileStats(target.dir)
        }
        val legacyStats = if (
            target !is ResolvedArtTarget.AppPrivateFallback && legacyPrivateDir.exists()
        ) {
            computeFileStats(legacyPrivateDir)
        } else {
            ArtworkCacheStats(0, 0L)
        }
        ArtworkCacheStats(
            fileCount = primaryStats.fileCount + legacyStats.fileCount,
            totalBytes = primaryStats.totalBytes + legacyStats.totalBytes
        )
    }

    private fun resolveFileDir(rootDir: File, segments: List<String>, create: Boolean): File? {
        var current = rootDir
        if (create && !current.exists()) current.mkdirs()
        for (segment in segments) {
            current = File(current, segment)
            if (create && !current.exists()) current.mkdirs()
        }
        return if (current.exists() && current.isDirectory) current else null
    }

    private fun writeToFileDir(
        rootDir: File,
        slot: ArtworkKeyMapper.MappedArtworkSlot,
        fileName: String,
        bytes: ByteArray
    ): String {
        if (!rootDir.exists()) rootDir.mkdirs()
        ensureNomedia(rootDir)
        val targetDir = resolveFileDir(rootDir, slot.relativeDirSegments, create = true)
            ?: error("Could not create media folder for $fileName.")
        deleteFromFileDir(rootDir, slot)
        val target = File(targetDir, fileName)
        val temp = File(targetDir, "$fileName.tmp")
        temp.writeBytes(bytes)
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        return StorageUriUtils.fileToUriString(target)
    }

    private fun findInFileDir(
        rootDir: File,
        slot: ArtworkKeyMapper.MappedArtworkSlot,
        caseInsensitive: Boolean = false
    ): File? {
        val targetDir = resolveFileDir(rootDir, slot.relativeDirSegments, create = false) ?: return null
        for (ext in ArtworkKeyMapper.SUPPORTED_EXTENSIONS) {
            val candidate = File(targetDir, "${slot.baseName}.$ext")
            if (candidate.exists() && candidate.length() > 0L) {
                return candidate
            }
        }
        if (caseInsensitive) {
            val targetLower = slot.baseName.lowercase()
            val files = targetDir.listFiles().orEmpty()
            for (file in files) {
                if (!file.isFile || file.length() <= 0L) continue
                val dot = file.name.lastIndexOf('.')
                if (dot <= 0) continue
                val ext = file.name.substring(dot + 1).lowercase()
                val stem = file.name.substring(0, dot).lowercase()
                if (ext in ArtworkKeyMapper.SUPPORTED_EXTENSIONS && stem == targetLower) {
                    return file
                }
            }
        }
        return null
    }

    private fun deleteFromFileDir(rootDir: File, slot: ArtworkKeyMapper.MappedArtworkSlot): Boolean {
        val targetDir = resolveFileDir(rootDir, slot.relativeDirSegments, create = false) ?: return false
        var deleted = false
        for (ext in ArtworkKeyMapper.SUPPORTED_EXTENSIONS) {
            val candidate = File(targetDir, "${slot.baseName}.$ext")
            if (candidate.exists()) {
                deleted = candidate.delete() || deleted
            }
        }
        return deleted
    }

    private fun clearFileRoot(rootDir: File, includeCustom: Boolean) {
        if (!rootDir.exists()) return
        rootDir.listFiles()?.forEach { entry ->
            val name = entry.name
            if (name == AppStorageLayout.NOMEDIA_FILE_NAME) return@forEach
            if (entry.isFile) {
                if (!includeCustom && name.startsWith(CUSTOM_FILE_PREFIX)) return@forEach
                runCatching { entry.delete() }
                return@forEach
            }
            if (!entry.isDirectory) return@forEach
            when {
                name == AppStorageLayout.ESDE_MEDIA_VIDEOS ||
                    name == AppStorageLayout.ESDE_MEDIA_MANUALS -> return@forEach
                name == AppStorageLayout.ESDE_MEDIA_CUSTOM -> {
                    if (includeCustom) deleteImagesInFileDir(entry, includeCustom = true)
                }
                name in AppStorageLayout.esdeClearableImageDirs -> {
                    deleteImagesInFileDir(entry, includeCustom)
                }
                else -> {
                    // ES-DE system folder (e.g. `snes/`, `n3ds/`, `psx/`): only clear image folders inside it.
                    entry.listFiles()?.forEach { childDir ->
                        if (!childDir.isDirectory) return@forEach
                        val childName = childDir.name.lowercase()
                        when {
                            childName == AppStorageLayout.ESDE_MEDIA_VIDEOS ||
                                childName == AppStorageLayout.ESDE_MEDIA_MANUALS -> return@forEach
                            childName == AppStorageLayout.ESDE_MEDIA_CUSTOM -> {
                                if (includeCustom) deleteImagesInFileDir(childDir, includeCustom = true)
                            }
                            childName in AppStorageLayout.esdeClearableImageDirs -> {
                                deleteImagesInFileDir(childDir, includeCustom)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun deleteImagesInFileDir(dir: File, includeCustom: Boolean) {
        dir.listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            if (file.name == AppStorageLayout.NOMEDIA_FILE_NAME) return@forEach
            if (!includeCustom && file.name.startsWith(CUSTOM_FILE_PREFIX)) return@forEach
            runCatching { file.delete() }
        }
    }

    private fun computeFileStats(rootDir: File): ArtworkCacheStats {
        if (!rootDir.exists()) return ArtworkCacheStats(0, 0L)
        var count = 0
        var total = 0L
        fun visit(dir: File, depth: Int) {
            dir.listFiles()?.forEach { entry ->
                val name = entry.name
                if (name == AppStorageLayout.NOMEDIA_FILE_NAME || name.endsWith(".tmp")) return@forEach
                if (entry.isDirectory) {
                    val lower = name.lowercase()
                    if (depth <= 1 && (lower == AppStorageLayout.ESDE_MEDIA_VIDEOS || lower == AppStorageLayout.ESDE_MEDIA_MANUALS)) {
                        return@forEach
                    }
                    visit(entry, depth + 1)
                } else if (entry.isFile && isCountableImageFile(name)) {
                    count++
                    total += entry.length()
                }
            }
        }
        visit(rootDir, 0)
        return ArtworkCacheStats(count, total)
    }

    private fun ensureNomedia(rootDir: File) {
        runCatching {
            val nomedia = File(rootDir, AppStorageLayout.NOMEDIA_FILE_NAME)
            if (!nomedia.exists()) nomedia.createNewFile()
        }
    }

    private fun resolveSafDir(
        treeUriString: String,
        segments: List<String>,
        create: Boolean
    ): DocumentFile? {
        var current = DocumentFile.fromTreeUri(appContext, Uri.parse(treeUriString)) ?: return null
        if (create && !current.canWrite()) return null
        if (create && current.findFile(AppStorageLayout.NOMEDIA_FILE_NAME) == null) {
            runCatching { current.createFile("application/octet-stream", AppStorageLayout.NOMEDIA_FILE_NAME) }
        }
        for (segment in segments) {
            val existing = current.findFile(segment)?.takeIf { it.isDirectory }
            current = existing ?: if (create) {
                current.createDirectory(segment) ?: return null
            } else {
                return null
            }
        }
        return current
    }

    private fun safFolderCacheKey(treeUri: String, segments: List<String>): String =
        "$treeUri|${segments.joinToString("/")}"

    private fun getSafFolderIndex(
        treeUriString: String,
        esdeSystem: String,
        mediaType: String
    ): Map<String, String> {
        val segments = listOf(esdeSystem, mediaType)
        val key = safFolderCacheKey(treeUriString, segments)
        val allowedExts = if (mediaType.equals(AppStorageLayout.ESDE_MEDIA_VIDEOS, ignoreCase = true)) {
            ArtworkKeyMapper.SUPPORTED_VIDEO_EXTENSIONS
        } else {
            ArtworkKeyMapper.SUPPORTED_EXTENSIONS
        }
        return safFolderListingCache.getOrPut(key) {
            runCatching {
                val dir = resolveSafDir(treeUriString, segments, create = false) ?: return@runCatching emptyMap()
                val map = HashMap<String, String>()
                dir.listFiles().forEach { entry ->
                    if (!entry.isFile || entry.length() <= 0L) return@forEach
                    val name = entry.name ?: return@forEach
                    val dot = name.lastIndexOf('.')
                    if (dot <= 0) return@forEach
                    val ext = name.substring(dot + 1).lowercase()
                    if (ext in allowedExts) {
                        val stem = name.substring(0, dot).lowercase()
                        map.putIfAbsent(stem, entry.uri.toString())
                    }
                }
                map
            }.getOrDefault(emptyMap())
        }
    }

    private fun writeVideoStreamToFileDir(
        rootDir: File,
        segments: List<String>,
        baseName: String,
        fileName: String,
        header: ByteArray,
        input: InputStream,
        maxBytes: Long
    ): String {
        if (!rootDir.exists()) rootDir.mkdirs()
        ensureNomedia(rootDir)
        val targetDir = resolveFileDir(rootDir, segments, create = true)
            ?: error("Could not create video folder for $fileName.")
        deleteVideoFromFileDir(rootDir, segments, baseName)
        val target = File(targetDir, fileName)
        val temp = File(targetDir, "$fileName.tmp")
        var total = 0L
        try {
            java.io.FileOutputStream(temp).use { out ->
                out.write(header)
                total += header.size
                if (total > maxBytes) error("Video preview exceeded ${maxBytes / (1024 * 1024)} MB safety limit.")
                val buf = ByteArray(32 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) error("Video preview exceeded ${maxBytes / (1024 * 1024)} MB safety limit.")
                    out.write(buf, 0, read)
                }
                out.flush()
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            return StorageUriUtils.fileToUriString(target)
        } catch (t: Throwable) {
            runCatching { temp.delete() }
            throw t
        }
    }

    private fun deleteVideoFromFileDir(rootDir: File, segments: List<String>, baseName: String): Boolean {
        val targetDir = resolveFileDir(rootDir, segments, create = false) ?: return false
        var deleted = false
        for (ext in ArtworkKeyMapper.SUPPORTED_VIDEO_EXTENSIONS) {
            val candidate = File(targetDir, "$baseName.$ext")
            if (candidate.exists()) {
                deleted = candidate.delete() || deleted
            }
        }
        return deleted
    }

    private fun writeVideoStreamToSafTree(
        treeUriString: String,
        segments: List<String>,
        baseName: String,
        fileName: String,
        ext: String,
        header: ByteArray,
        input: InputStream,
        maxBytes: Long
    ): String? = runCatching {
        val targetDir = resolveSafDir(treeUriString, segments, create = true) ?: return null
        val existing = targetDir.listFiles()
        ArtworkKeyMapper.SUPPORTED_VIDEO_EXTENSIONS.forEach { oldExt ->
            val oldName = "$baseName.$oldExt"
            existing.firstOrNull { it.isFile && it.name.equals(oldName, ignoreCase = true) }?.let {
                runCatching { it.delete() }
            }
        }
        val mime = ArtworkKeyMapper.videoMimeTypeForExtension(ext)
        val targetDoc = targetDir.createFile(mime, fileName) ?: return null
        var exceeded = false
        val written = appContext.contentResolver.openOutputStream(targetDoc.uri)?.use { out ->
            var total = 0L
            out.write(header)
            total += header.size
            val buf = ByteArray(32 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    exceeded = true
                    break
                }
                out.write(buf, 0, read)
            }
            out.flush()
            !exceeded
        } ?: false
        if (!written || exceeded) {
            runCatching { targetDoc.delete() }
            return null
        }
        targetDoc.uri.toString()
    }.getOrNull()

    private fun findInSafTree(treeUriString: String, slot: ArtworkKeyMapper.MappedArtworkSlot): String? =
        runCatching {
            val targetDir = resolveSafDir(treeUriString, slot.relativeDirSegments, create = false) ?: return null
            val children = targetDir.listFiles()
            val targetLower = slot.baseName.lowercase()
            for (ext in ArtworkKeyMapper.SUPPORTED_EXTENSIONS) {
                val targetName = "${slot.baseName}.$ext"
                val hit = children.firstOrNull { it.isFile && it.name == targetName && it.length() > 0L }
                if (hit != null) return hit.uri.toString()
            }
            children.firstOrNull { entry ->
                val name = entry.name ?: return@firstOrNull false
                val dot = name.lastIndexOf('.')
                if (dot <= 0 || !entry.isFile || entry.length() <= 0L) return@firstOrNull false
                val ext = name.substring(dot + 1).lowercase()
                ext in ArtworkKeyMapper.SUPPORTED_EXTENSIONS &&
                    name.substring(0, dot).lowercase() == targetLower
            }?.uri?.toString()
        }.getOrNull()

    private fun writeToSafTree(
        treeUriString: String,
        slot: ArtworkKeyMapper.MappedArtworkSlot,
        fileName: String,
        ext: String,
        bytes: ByteArray
    ): String? = runCatching {
        val targetDir = resolveSafDir(treeUriString, slot.relativeDirSegments, create = true) ?: return null
        val existing = targetDir.listFiles()
        ArtworkKeyMapper.SUPPORTED_EXTENSIONS.forEach { oldExt ->
            val oldName = "${slot.baseName}.$oldExt"
            existing.firstOrNull { it.isFile && it.name == oldName }?.let { runCatching { it.delete() } }
        }

        val mime = ArtworkKeyMapper.mimeTypeForExtension(ext)
        val targetDoc = targetDir.createFile(mime, fileName) ?: return null
        val written = appContext.contentResolver.openOutputStream(targetDoc.uri)?.use { out ->
            out.write(bytes)
            out.flush()
            true
        } ?: false
        if (!written) {
            runCatching { targetDoc.delete() }
            return null
        }
        targetDoc.uri.toString()
    }.getOrNull()

    private fun deleteFromSafTree(treeUriString: String, slot: ArtworkKeyMapper.MappedArtworkSlot): Boolean =
        runCatching {
            val targetDir = resolveSafDir(treeUriString, slot.relativeDirSegments, create = false) ?: return false
            var deleted = false
            val children = targetDir.listFiles()
            ArtworkKeyMapper.SUPPORTED_EXTENSIONS.forEach { ext ->
                val targetName = "${slot.baseName}.$ext"
                children.firstOrNull { it.isFile && it.name == targetName }?.let {
                    if (it.delete()) deleted = true
                }
            }
            deleted
        }.getOrDefault(false)

    private fun clearSafTree(treeUriString: String, includeCustom: Boolean) {
        runCatching {
            val rootDoc = DocumentFile.fromTreeUri(appContext, Uri.parse(treeUriString)) ?: return
            rootDoc.listFiles().forEach { entry ->
                val name = entry.name.orEmpty()
                if (name == AppStorageLayout.NOMEDIA_FILE_NAME) return@forEach
                if (entry.isFile) {
                    if (!includeCustom && name.startsWith(CUSTOM_FILE_PREFIX)) return@forEach
                    runCatching { entry.delete() }
                    return@forEach
                }
                if (!entry.isDirectory) return@forEach
                val lower = name.lowercase()
                when {
                    lower == AppStorageLayout.ESDE_MEDIA_VIDEOS ||
                        lower == AppStorageLayout.ESDE_MEDIA_MANUALS -> return@forEach
                    lower == AppStorageLayout.ESDE_MEDIA_CUSTOM -> {
                        if (includeCustom) deleteImagesInSafDir(entry, includeCustom = true)
                    }
                    lower in AppStorageLayout.esdeClearableImageDirs -> {
                        deleteImagesInSafDir(entry, includeCustom)
                    }
                    else -> {
                        entry.listFiles().forEach { childDir ->
                            if (!childDir.isDirectory) return@forEach
                            val childName = childDir.name.orEmpty().lowercase()
                            when {
                                childName == AppStorageLayout.ESDE_MEDIA_VIDEOS ||
                                    childName == AppStorageLayout.ESDE_MEDIA_MANUALS -> return@forEach
                                childName == AppStorageLayout.ESDE_MEDIA_CUSTOM -> {
                                    if (includeCustom) deleteImagesInSafDir(childDir, includeCustom = true)
                                }
                                childName in AppStorageLayout.esdeClearableImageDirs -> {
                                    deleteImagesInSafDir(childDir, includeCustom)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun deleteImagesInSafDir(dir: DocumentFile, includeCustom: Boolean) {
        dir.listFiles().forEach { file ->
            if (!file.isFile) return@forEach
            val name = file.name.orEmpty()
            if (name == AppStorageLayout.NOMEDIA_FILE_NAME) return@forEach
            if (!includeCustom && name.startsWith(CUSTOM_FILE_PREFIX)) return@forEach
            runCatching { file.delete() }
        }
    }

    private fun computeSafStats(treeUriString: String): ArtworkCacheStats = runCatching {
        val rootDoc = DocumentFile.fromTreeUri(appContext, Uri.parse(treeUriString))
            ?: return ArtworkCacheStats(0, 0L)
        var count = 0
        var total = 0L
        fun visit(dir: DocumentFile, depth: Int) {
            dir.listFiles().forEach { entry ->
                val name = entry.name.orEmpty()
                if (name == AppStorageLayout.NOMEDIA_FILE_NAME || name.endsWith(".tmp")) return@forEach
                if (entry.isDirectory) {
                    val lower = name.lowercase()
                    if (depth <= 1 && (lower == AppStorageLayout.ESDE_MEDIA_VIDEOS || lower == AppStorageLayout.ESDE_MEDIA_MANUALS)) {
                        return@forEach
                    }
                    visit(entry, depth + 1)
                } else if (entry.isFile && isCountableImageFile(name)) {
                    count++
                    total += entry.length().coerceAtLeast(0L)
                }
            }
        }
        visit(rootDoc, 0)
        ArtworkCacheStats(count, total)
    }.getOrDefault(ArtworkCacheStats(0, 0L))

    private fun isCountableImageFile(fileName: String): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext in ArtworkKeyMapper.SUPPORTED_EXTENSIONS
    }

    private fun legacyFileForKey(cacheKey: String): File {
        val hash = ArtworkKeyMapper.sha256Hex(cacheKey)
        val prefix = if (cacheKey.startsWith(CUSTOM_KEY_PREFIX)) CUSTOM_FILE_PREFIX else ""
        return File(legacyPrivateDir, "$prefix$hash.img")
    }

    companion object {
        const val CUSTOM_KEY_PREFIX = "custom_"
        private const val CUSTOM_FILE_PREFIX = "custom_"
        const val DEFAULT_MAX_IMPORT_BYTES = 10L * 1024L * 1024L
        const val DEFAULT_MAX_VIDEO_BYTES = 48L * 1024L * 1024L

        fun isLocalArtworkUri(uri: String?): Boolean =
            !uri.isNullOrBlank() && (uri.startsWith("file://") || uri.startsWith("content://"))

        fun isCustomArtworkUri(uri: String?): Boolean {
            if (!isLocalArtworkUri(uri)) return false
            val decoded = runCatching {
                URLDecoder.decode(uri!!, Charsets.UTF_8.name())
            }.getOrDefault(uri!!)
            val pathOnly = decoded.substringBefore('?').substringBefore('#')
            if (pathOnly.contains("/${AppStorageLayout.ESDE_MEDIA_CUSTOM}/")) {
                return true
            }
            val fileName = pathOnly.substringAfterLast('/')
            return fileName.startsWith(CUSTOM_FILE_PREFIX)
        }
    }
}
