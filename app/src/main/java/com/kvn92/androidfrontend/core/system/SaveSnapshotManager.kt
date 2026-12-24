package com.kvn92.androidfrontend.core.system

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.json.intVal
import com.kvn92.androidfrontend.core.json.longVal
import com.kvn92.androidfrontend.core.json.str
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.model.SaveFolderEntry
import com.kvn92.androidfrontend.data.model.SaveSnapshotSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class SaveZipManifestEntry(
    val id: String,
    val label: String,
    val consoleId: String? = null
)

data class SaveZipManifest(
    val schemaVersion: Int = 1,
    val exportedAtEpochMs: Long,
    val folders: List<SaveZipManifestEntry>
)

/**
 * Pure Kotlin JSON codec for persisted SAF save folder entries.
 */
object SaveFolderRegistryCodec {
    fun encode(entries: List<SaveFolderEntry>): String {
        if (entries.isEmpty()) return "[]"
        val list = entries.map { entry ->
            linkedMapOf<String, Any?>(
                "id" to entry.id,
                "label" to entry.label,
                "treeUri" to entry.treeUri,
                "consoleId" to entry.consoleId
            )
        }
        return SimpleJson.stringify(list, pretty = false)
    }

    @Suppress("UNCHECKED_CAST")
    fun decode(json: String): List<SaveFolderEntry> {
        if (json.isBlank() || json == "[]") return emptyList()
        return runCatching {
            val arr = SimpleJson.parse(json) as? List<Any?> ?: return@runCatching emptyList()
            arr.mapNotNull { raw ->
                val obj = raw as? Map<String, Any?> ?: return@mapNotNull null
                val id = obj.str("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val label = obj.str("label")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val uri = obj.str("treeUri")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                SaveFolderEntry(
                    id = id,
                    label = label,
                    treeUri = uri,
                    consoleId = obj.str("consoleId")?.takeIf { it.isNotBlank() }
                )
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Pure Kotlin ZIP path sanitizer, manifest codec, and in-memory ZIP helpers
 * with strict Zip-Slip protection (zero Android imports for JVM tests).
 */
object SaveZipManifestCodec {
    const val MANIFEST_ENTRY_NAME = "manifest.json"
    const val BACKUP_ENTRY_NAME = "launcher_backup.json"
    const val SAVES_PREFIX = "saves/"

    fun sanitizeEntryPath(rawPath: String): String? {
        if (rawPath.isEmpty() || rawPath.contains('\\') || rawPath.startsWith('/')) {
            return null
        }
        val segments = rawPath.split('/')
        if (segments.any { it.isEmpty() || it == "." || it == ".." }) {
            return null
        }
        return segments.joinToString("/")
    }

    fun encodeManifest(manifest: SaveZipManifest): String {
        val root = linkedMapOf<String, Any?>(
            "schemaVersion" to manifest.schemaVersion,
            "exportedAtEpochMs" to manifest.exportedAtEpochMs,
            "folders" to manifest.folders.map { f ->
                linkedMapOf<String, Any?>(
                    "id" to f.id,
                    "label" to f.label,
                    "consoleId" to f.consoleId
                )
            }
        )
        return SimpleJson.stringify(root, pretty = true)
    }

    @Suppress("UNCHECKED_CAST")
    fun decodeManifest(json: String): Result<SaveZipManifest> = runCatching {
        val root = SimpleJson.parse(json) as? Map<String, Any?>
            ?: error("Snapshot manifest is not valid JSON.")
        val schemaVersion = root.intVal("schemaVersion") ?: 1
        val exportedAt = root.longVal("exportedAtEpochMs") ?: 0L
        val folders = (root["folders"] as? List<Any?>).orEmpty().mapNotNull { raw ->
            val obj = raw as? Map<String, Any?> ?: return@mapNotNull null
            val id = obj.str("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val label = obj.str("label")?.takeIf { it.isNotBlank() } ?: id
            SaveZipManifestEntry(
                id = id,
                label = label,
                consoleId = obj.str("consoleId")?.takeIf { it.isNotBlank() }
            )
        }
        SaveZipManifest(
            schemaVersion = schemaVersion,
            exportedAtEpochMs = exportedAt,
            folders = folders
        )
    }

    fun writeInMemoryZip(entries: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            for ((rawPath, bytes) in entries) {
                val safePath = sanitizeEntryPath(rawPath)
                    ?: throw IllegalArgumentException("Unsafe ZIP entry path: $rawPath")
                zos.putNextEntry(ZipEntry(safePath))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }

    fun readInMemoryZip(zipBytes: ByteArray): Result<Map<String, ByteArray>> = runCatching {
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) {
                    zis.closeEntry()
                    continue
                }
                val safePath = sanitizeEntryPath(entry.name)
                    ?: error("Rejected unsafe archive path: ${entry.name}")
                entries[safePath] = zis.readBytes()
                zis.closeEntry()
            }
        }
        entries
    }
}

/**
 * Exports and restores user-registered emulator save folders as timestamped SAF ZIP snapshots
 * with optional bundled `launcher_backup.json` and strict Zip-Slip protection.
 */
class SaveSnapshotManager(
    private val context: Context,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val backupManager: LauncherBackupManager
) {
    suspend fun getSaveFolders(): List<SaveFolderEntry> {
        val json = preferencesDataSource.preferencesFlow.first().saveFolderEntriesJson
        return SaveFolderRegistryCodec.decode(json)
    }

    suspend fun addSaveFolder(treeUri: Uri, customLabel: String? = null): Result<SaveFolderEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val doc = DocumentFile.fromTreeUri(context, treeUri)
                    ?: error("Selected folder could not be opened.")
                val uriStr = treeUri.toString()
                val existing = getSaveFolders()
                existing.firstOrNull { it.treeUri == uriStr }?.let { return@runCatching it }

                val label = customLabel?.trim()?.takeIf { it.isNotEmpty() }
                    ?: doc.name?.takeIf { it.isNotBlank() }
                    ?: "Save Folder ${existing.size + 1}"
                val entry = SaveFolderEntry(
                    id = "save_${UUID.randomUUID().toString().take(8)}",
                    label = label,
                    treeUri = uriStr
                )
                preferencesDataSource.setSaveFolderEntriesJson(
                    SaveFolderRegistryCodec.encode(existing + entry)
                )
                entry
            }
        }

    suspend fun removeSaveFolder(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val updated = getSaveFolders().filterNot { it.id == id }
            preferencesDataSource.setSaveFolderEntriesJson(SaveFolderRegistryCodec.encode(updated))
        }
    }

    suspend fun exportSnapshotZip(
        targetUri: Uri,
        includeLauncherBackup: Boolean
    ): Result<SaveSnapshotSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val outputStream = context.contentResolver.openOutputStream(targetUri)
                ?: error("Could not create snapshot ZIP at the selected location.")
            exportSnapshotToStream(outputStream, includeLauncherBackup)
        }
    }

    suspend fun exportSnapshotToFile(
        targetFile: File,
        includeLauncherBackup: Boolean
    ): Result<SaveSnapshotSummary> = withContext(Dispatchers.IO) {
        runCatching {
            targetFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
            exportSnapshotToStream(FileOutputStream(targetFile), includeLauncherBackup)
        }
    }

    private suspend fun exportSnapshotToStream(
        outputStream: OutputStream,
        includeLauncherBackup: Boolean
    ): SaveSnapshotSummary {
        val folders = getSaveFolders()
        if (folders.isEmpty() && !includeLauncherBackup) {
            error("Add at least one emulator save folder first.")
        }

        val manifest = SaveZipManifest(
            exportedAtEpochMs = System.currentTimeMillis(),
            folders = folders.map { SaveZipManifestEntry(it.id, it.label, it.consoleId) }
        )

        var filesWritten = 0
        var totalBytes = 0L

        outputStream.use { rawOut ->
            ZipOutputStream(rawOut).use { zos ->
                val manifestBytes = SaveZipManifestCodec.encodeManifest(manifest)
                    .toByteArray(Charsets.UTF_8)
                zos.putNextEntry(ZipEntry(SaveZipManifestCodec.MANIFEST_ENTRY_NAME))
                zos.write(manifestBytes)
                zos.closeEntry()
                totalBytes += manifestBytes.size

                if (includeLauncherBackup) {
                    val backupJson = backupManager.buildBackupJsonString()
                    val backupBytes = backupJson.toByteArray(Charsets.UTF_8)
                    zos.putNextEntry(ZipEntry(SaveZipManifestCodec.BACKUP_ENTRY_NAME))
                    zos.write(backupBytes)
                    zos.closeEntry()
                    totalBytes += backupBytes.size
                    filesWritten++
                }

                for (folder in folders) {
                    val tree = DocumentFile.fromTreeUri(context, Uri.parse(folder.treeUri))
                        ?: continue
                    val folderResult = writeDirectoryToZip(
                        zos = zos,
                        dir = tree,
                        relativePrefix = "${SaveZipManifestCodec.SAVES_PREFIX}${folder.id}",
                        maxFilesRemaining = MAX_FILES - filesWritten,
                        maxBytesRemaining = MAX_TOTAL_BYTES - totalBytes
                    )
                    filesWritten += folderResult.first
                    totalBytes += folderResult.second
                }
            }
        }

        return SaveSnapshotSummary(
            foldersIncluded = folders.size,
            filesProcessed = filesWritten,
            totalBytes = totalBytes,
            includedBackupJson = includeLauncherBackup
        )
    }

    suspend fun restoreSnapshotZip(sourceUri: Uri): Result<SaveSnapshotSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val registeredFolders = getSaveFolders().associateBy { it.id }
                var manifest: SaveZipManifest? = null
                var backupRestored = false
                var filesRestored = 0
                var bytesRestored = 0L
                val touchedFolderIds = LinkedHashSet<String>()

                val inputStream = context.contentResolver.openInputStream(sourceUri)
                    ?: error("Could not open the selected snapshot ZIP.")

                inputStream.use { rawIn ->
                    ZipInputStream(rawIn).use { zis ->
                        while (true) {
                            val entry = zis.nextEntry ?: break
                            if (entry.isDirectory) {
                                zis.closeEntry()
                                continue
                            }
                            val safePath = SaveZipManifestCodec.sanitizeEntryPath(entry.name)
                                ?: error("Blocked unsafe path in snapshot ZIP: ${entry.name}")

                            when {
                                safePath == SaveZipManifestCodec.MANIFEST_ENTRY_NAME -> {
                                    val text = readBoundedBytes(zis, 1024 * 1024)
                                        .toString(Charsets.UTF_8)
                                    manifest = SaveZipManifestCodec.decodeManifest(text).getOrNull()
                                }

                                safePath == SaveZipManifestCodec.BACKUP_ENTRY_NAME -> {
                                    val jsonText = readBoundedBytes(zis, 10 * 1024 * 1024)
                                        .toString(Charsets.UTF_8)
                                    backupManager.restoreFromJsonString(jsonText).getOrThrow()
                                    backupRestored = true
                                }

                                safePath.startsWith(SaveZipManifestCodec.SAVES_PREFIX) -> {
                                    val sub = safePath.removePrefix(SaveZipManifestCodec.SAVES_PREFIX)
                                    val slash = sub.indexOf('/')
                                    if (slash > 0 && slash < sub.lastIndex) {
                                        val folderId = sub.substring(0, slash)
                                        val relativeFilePath = sub.substring(slash + 1)
                                        val targetFolder = registeredFolders[folderId]
                                        if (targetFolder != null) {
                                            val rootDoc = DocumentFile.fromTreeUri(
                                                context,
                                                Uri.parse(targetFolder.treeUri)
                                            )
                                            if (rootDoc != null && rootDoc.canWrite()) {
                                                val written = writeRelativePathToTree(
                                                    root = rootDoc,
                                                    relativePath = relativeFilePath,
                                                    stream = zis,
                                                    maxFileBytes = MAX_SINGLE_FILE_BYTES
                                                )
                                                filesRestored++
                                                bytesRestored += written
                                                touchedFolderIds.add(folderId)
                                            }
                                        }
                                    }
                                }
                            }
                            zis.closeEntry()
                            if (bytesRestored > MAX_TOTAL_BYTES || filesRestored > MAX_FILES) {
                                error("Snapshot exceeded safety limits (${MAX_FILES} files / 256 MB).")
                            }
                        }
                    }
                }

                SaveSnapshotSummary(
                    foldersIncluded = touchedFolderIds.size.ifZero(manifest?.folders?.size ?: 0),
                    filesProcessed = filesRestored,
                    totalBytes = bytesRestored,
                    includedBackupJson = backupRestored
                )
            }
        }

    private fun writeDirectoryToZip(
        zos: ZipOutputStream,
        dir: DocumentFile,
        relativePrefix: String,
        maxFilesRemaining: Int,
        maxBytesRemaining: Long
    ): Pair<Int, Long> {
        var filesCount = 0
        var bytesCount = 0L
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return 0 to 0L
        for (child in children) {
            if (filesCount >= maxFilesRemaining || bytesCount >= maxBytesRemaining) break
            val name = child.name?.takeIf { it.isNotBlank() && !it.startsWith(".") } ?: continue
            val entryPath = "$relativePrefix/$name"
            val safePath = SaveZipManifestCodec.sanitizeEntryPath(entryPath) ?: continue
            if (child.isDirectory) {
                val nested = writeDirectoryToZip(
                    zos = zos,
                    dir = child,
                    relativePrefix = safePath,
                    maxFilesRemaining = maxFilesRemaining - filesCount,
                    maxBytesRemaining = maxBytesRemaining - bytesCount
                )
                filesCount += nested.first
                bytesCount += nested.second
            } else if (child.isFile) {
                val size = child.length()
                if (size > MAX_SINGLE_FILE_BYTES) continue
                val input = runCatching {
                    context.contentResolver.openInputStream(child.uri)
                }.getOrNull() ?: continue
                input.use { stream ->
                    zos.putNextEntry(ZipEntry(safePath))
                    val buffer = ByteArray(16 * 1024)
                    while (bytesCount < maxBytesRemaining) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        zos.write(buffer, 0, read)
                        bytesCount += read
                    }
                    zos.closeEntry()
                    filesCount++
                }
            }
        }
        return filesCount to bytesCount
    }

    private fun writeRelativePathToTree(
        root: DocumentFile,
        relativePath: String,
        stream: ZipInputStream,
        maxFileBytes: Long
    ): Long {
        val parts = relativePath.split('/').filter { it.isNotBlank() }
        if (parts.isEmpty()) return 0L
        var currentDir = root
        for (i in 0 until parts.lastIndex) {
            val seg = parts[i]
            currentDir = currentDir.findFile(seg)?.takeIf { it.isDirectory }
                ?: currentDir.createDirectory(seg)
                ?: error("Could not create save subfolder '$seg'.")
        }
        val fileName = parts.last()
        currentDir.findFile(fileName)?.takeIf { it.isFile }?.delete()
        val targetDoc = currentDir.createFile("application/octet-stream", fileName)
            ?: error("Could not restore save file '$fileName'.")
        var written = 0L
        val out = context.contentResolver.openOutputStream(targetDoc.uri)
            ?: error("Could not write save file '$fileName'.")
        out.use { output ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                written += read
                if (written > maxFileBytes) {
                    targetDoc.delete()
                    error("Save file '$fileName' exceeded single-file safety limit.")
                }
                output.write(buffer, 0, read)
            }
            output.flush()
        }
        return written
    }

    private fun readBoundedBytes(stream: ZipInputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0L
        while (true) {
            val read = stream.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                error("Archive metadata file exceeded safety size limit.")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun Int.ifZero(fallback: Int): Int = if (this == 0) fallback else this

    companion object {
        private const val MAX_FILES = 2_000
        private const val MAX_SINGLE_FILE_BYTES = 32L * 1024L * 1024L
        private const val MAX_TOTAL_BYTES = 256L * 1024L * 1024L
    }
}
