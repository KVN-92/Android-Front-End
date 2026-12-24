package com.kvn92.androidfrontend.core.system

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.documentfile.provider.DocumentFile
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

data class GuideSource(
    val uri: String,
    val displayName: String,
    val isPdf: Boolean
)

data class RenderedPdfPage(
    val bitmap: ImageBitmap,
    val pageIndex: Int,
    val pageCount: Int
)

/**
 * Pure Kotlin guide/manual filename matcher (zero Android imports for JVM testing).
 */
object GuideFileMatcher {
    private val GUIDE_EXTENSIONS = setOf("pdf", "txt", "md")
    private val TAG_REGEX = Regex("""\([^)]*\)|\[[^]]*]""")
    private val TOKEN_SPLIT = Regex("""[^a-z0-9]+""")

    fun isSupportedGuideFile(fileName: String): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext in GUIDE_EXTENSIONS
    }

    fun isPdfFile(fileName: String): Boolean =
        fileName.substringAfterLast('.', "").equals("pdf", ignoreCase = true)

    fun findBestMatch(gameTitle: String, candidateFileNames: List<String>): String? {
        val supported = candidateFileNames.filter(::isSupportedGuideFile)
        if (supported.isEmpty()) return null

        val targetNorm = normalize(gameTitle)
        if (targetNorm.isEmpty()) return null
        val targetTokens = tokenize(gameTitle)

        var bestName: String? = null
        var bestScore = 0.0

        for (fileName in supported) {
            val stem = fileName.substringBeforeLast('.', fileName)
            val candNorm = normalize(stem)
            if (candNorm.isEmpty()) continue

            val score = when {
                candNorm == targetNorm -> 100.0
                candNorm.startsWith(targetNorm) || targetNorm.startsWith(candNorm) -> 85.0
                candNorm.contains(targetNorm) || targetNorm.contains(candNorm) -> 70.0
                else -> {
                    val candTokens = tokenize(stem)
                    if (targetTokens.isEmpty() || candTokens.isEmpty()) {
                        0.0
                    } else {
                        val overlap = targetTokens.intersect(candTokens).size.toDouble()
                        val union = targetTokens.union(candTokens).size.toDouble()
                        val ratio = overlap / union
                        if (ratio >= 0.5) ratio * 65.0 else 0.0
                    }
                }
            }

            if (score > bestScore || (score == bestScore && bestName != null && isPdfFile(fileName) && !isPdfFile(bestName))) {
                bestScore = score
                bestName = fileName
            }
        }
        return bestName
    }

    private fun normalize(raw: String): String =
        raw.replace(TAG_REGEX, " ")
            .lowercase()
            .replace(Regex("[^a-z0-9]"), "")

    private fun tokenize(raw: String): Set<String> =
        raw.replace(TAG_REGEX, " ")
            .lowercase()
            .split(TOKEN_SPLIT)
            .filter { it.length >= 2 && it !in STOP_WORDS }
            .toSet()

    private val STOP_WORDS = setOf("the", "of", "and", "manual", "guide", "walkthrough", "faq", "usa", "eur", "jpn")
}

/**
 * Discovers and renders offline PDF manuals and TXT/MD walkthroughs in ES-DE order:
 * 1) Per-game override URI
 * 2) Active ES-DE `downloaded_media/<esde_system>/manuals/` (default or custom SAF media folder)
 * 3) Legacy `<romRoot>/manuals/` and `<romRoot>/guides/`
 */
class GuideDocumentLoader(
    private val context: Context,
    private val appStorageManager: AppStorageManager,
    private val preferencesDataSource: LauncherPreferencesDataSource
) {
    suspend fun discoverGuide(
        romRootUri: String?,
        consoleId: String,
        gameTitle: String,
        overrideUri: String?
    ): GuideSource? = withContext(Dispatchers.IO) {
        if (!overrideUri.isNullOrBlank()) {
            if (StorageUriUtils.isFileUri(overrideUri)) {
                val file = StorageUriUtils.fileFromUriString(overrideUri)
                if (file != null && file.exists()) {
                    return@withContext GuideSource(
                        uri = overrideUri,
                        displayName = file.name,
                        isPdf = GuideFileMatcher.isPdfFile(file.name)
                    )
                }
            } else {
                val uri = runCatching { Uri.parse(overrideUri) }.getOrNull()
                if (uri != null) {
                    val doc = runCatching { DocumentFile.fromSingleUri(context, uri) }.getOrNull()
                    val name = doc?.name?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment ?: "Local Guide"
                    val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
                    val isPdf = mime.contains("pdf", ignoreCase = true) || GuideFileMatcher.isPdfFile(name)
                    return@withContext GuideSource(uri = overrideUri, displayName = name, isPdf = isPdf)
                }
            }
        }

        val cleanConsole = consoleId.lowercase().removePrefix("romm_")
        val esdeSystem = EsdeNaming.systemFolderForConsoleId(consoleId)
        val systemCandidates = listOf(esdeSystem, cleanConsole).distinct()
        val prefs = preferencesDataSource.preferencesFlow.first()
        val customMediaUri = prefs.artworkFolderUri?.takeIf { it.isNotBlank() }

        // 1) Active ES-DE downloaded_media/<esde_system>/manuals/ (default or custom SAF media folder).
        when (val mediaTarget = appStorageManager.resolveEffectiveGameArtTarget(customMediaUri)) {
            is ResolvedArtTarget.SafTree -> {
                runCatching {
                    val rootDoc = DocumentFile.fromTreeUri(context, Uri.parse(mediaTarget.treeUri))
                    val sysDir = rootDoc?.findFile(esdeSystem)?.takeIf { it.isDirectory }
                    val manualsDir = sysDir?.findFile(AppStorageLayout.ESDE_MEDIA_MANUALS)?.takeIf { it.isDirectory }
                    manualsDir?.let { findGuideInSafDirs(listOf(it), gameTitle) }
                }.getOrNull()?.let { return@withContext it }
            }
            is ResolvedArtTarget.DirectDir -> {
                val sysManualDir = File(File(mediaTarget.dir, esdeSystem), AppStorageLayout.ESDE_MEDIA_MANUALS)
                if (sysManualDir.isDirectory) {
                    findGuideInFileDirs(listOf(sysManualDir), gameTitle)?.let { return@withContext it }
                }
            }
            is ResolvedArtTarget.AppPrivateFallback -> Unit
        }

        // 1b) Sibling downloaded_media/<esde_system>/manuals/ beside active ROM root or secondary SD card folder.
        val siblingMediaDirs = buildList {
            listOfNotNull(romRootUri, prefs.secondaryRomFolderUri)
                .distinct()
                .forEach { uriStr ->
                    val folder = appStorageManager.resolveFolderForUri(uriStr)
                    if (folder is ResolvedFolder.DirectDir) {
                        addAll(appStorageManager.discoverSiblingMediaDirs(folder.dir))
                    }
                }
        }.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
        for (siblingRoot in siblingMediaDirs) {
            val sysManualDir = File(File(siblingRoot, esdeSystem), AppStorageLayout.ESDE_MEDIA_MANUALS)
            if (sysManualDir.isDirectory) {
                findGuideInFileDirs(listOf(sysManualDir), gameTitle)?.let { return@withContext it }
            }
        }

        // 2) Legacy ROM-root `manuals/` and `guides/` fallback.
        val legacyFolders = listOf(AppStorageLayout.ESDE_MEDIA_MANUALS, "guides")
        if (!romRootUri.isNullOrBlank()) {
            if (StorageUriUtils.isFileUri(romRootUri)) {
                val rootDir = StorageUriUtils.fileFromUriString(romRootUri)
                if (rootDir != null && rootDir.isDirectory) {
                    val fileDirs = mutableListOf<File>()
                    for (folder in legacyFolders) {
                        val baseDir = rootDir.listFiles()?.firstOrNull {
                            it.isDirectory && it.name.equals(folder, ignoreCase = true)
                        } ?: continue
                        for (slug in systemCandidates) {
                            baseDir.listFiles()?.firstOrNull {
                                it.isDirectory && it.name.equals(slug, ignoreCase = true)
                            }?.let { fileDirs.add(it) }
                        }
                        fileDirs.add(baseDir)
                    }
                    findGuideInFileDirs(fileDirs, gameTitle)?.let { return@withContext it }
                }
            } else {
                val rootUri = runCatching { Uri.parse(romRootUri) }.getOrNull()
                val rootDoc = rootUri?.let { runCatching { DocumentFile.fromTreeUri(context, it) }.getOrNull() }
                if (rootDoc != null) {
                    val searchDirs = mutableListOf<DocumentFile>()
                    for (folder in legacyFolders) {
                        val baseDir = rootDoc.listFiles().firstOrNull {
                            it.isDirectory && it.name.equals(folder, ignoreCase = true)
                        } ?: continue
                        for (slug in systemCandidates) {
                            baseDir.listFiles().firstOrNull {
                                it.isDirectory && it.name.equals(slug, ignoreCase = true)
                            }?.let { searchDirs.add(it) }
                        }
                        searchDirs.add(baseDir)
                    }
                    findGuideInSafDirs(searchDirs, gameTitle)?.let { return@withContext it }
                }
            }
        }

        null
    }

    private fun findGuideInSafDirs(dirs: List<DocumentFile>, gameTitle: String): GuideSource? {
        for (dir in dirs) {
            val files = runCatching { dir.listFiles().filter { it.isFile && !it.name.isNullOrBlank() } }
                .getOrNull()
                .orEmpty()
            val byName = files.associateBy { it.name!! }
            val matchedName = GuideFileMatcher.findBestMatch(gameTitle, byName.keys.toList())
            if (matchedName != null) {
                val doc = byName[matchedName] ?: continue
                return GuideSource(
                    uri = doc.uri.toString(),
                    displayName = matchedName,
                    isPdf = GuideFileMatcher.isPdfFile(matchedName)
                )
            }
        }
        return null
    }

    private fun findGuideInFileDirs(dirs: List<File>, gameTitle: String): GuideSource? {
        for (dir in dirs) {
            val files = dir.listFiles()?.filter { it.isFile && it.name.isNotBlank() }.orEmpty()
            val byName = files.associateBy { it.name }
            val matchedName = GuideFileMatcher.findBestMatch(gameTitle, byName.keys.toList())
            if (matchedName != null) {
                val file = byName[matchedName] ?: continue
                return GuideSource(
                    uri = StorageUriUtils.fileToUriString(file),
                    displayName = matchedName,
                    isPdf = GuideFileMatcher.isPdfFile(matchedName)
                )
            }
        }
        return null
    }

    suspend fun loadTextContent(uriString: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val inputStream = if (StorageUriUtils.isFileUri(uriString)) {
                val file = StorageUriUtils.fileFromUriString(uriString)
                    ?: error("Could not resolve local guide path.")
                file.inputStream()
            } else {
                context.contentResolver.openInputStream(Uri.parse(uriString))
                    ?: error("Could not open guide file.")
            }
            inputStream.use { input ->
                val buffer = ByteArray(8 * 1024)
                val out = ByteArrayOutputStream()
                var total = 0
                while (total < MAX_TEXT_BYTES) {
                    val read = input.read(buffer, 0, minOf(buffer.size, MAX_TEXT_BYTES - total))
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                    total += read
                }
                val text = out.toString(Charsets.UTF_8.name())
                if (total >= MAX_TEXT_BYTES) "$text\n\n[Truncated at 512 KB for smooth reading]" else text
            }
        }
    }

    suspend fun renderPdfPage(uriString: String, pageIndex: Int): Result<RenderedPdfPage> =
        withContext(Dispatchers.IO) {
            runCatching {
                val pfd = if (StorageUriUtils.isFileUri(uriString)) {
                    val file = StorageUriUtils.fileFromUriString(uriString)
                        ?: error("Could not resolve local PDF manual path.")
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                } else {
                    context.contentResolver.openFileDescriptor(Uri.parse(uriString), "r")
                        ?: error("Could not open PDF manual.")
                }
                pfd.use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        if (renderer.pageCount <= 0) {
                            error("This PDF manual has no pages.")
                        }
                        val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                        renderer.openPage(safeIndex).use { page ->
                            val targetWidth = 760
                            val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1).toFloat()
                            val targetHeight = (page.height * scale).toInt().coerceIn(240, 1280)
                            val bitmap = Bitmap.createBitmap(
                                targetWidth,
                                targetHeight,
                                Bitmap.Config.ARGB_8888
                            )
                            val canvas = Canvas(bitmap)
                            canvas.drawColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            RenderedPdfPage(
                                bitmap = bitmap.asImageBitmap(),
                                pageIndex = safeIndex,
                                pageCount = renderer.pageCount
                            )
                        }
                    }
                }
            }
        }

    companion object {
        private const val MAX_TEXT_BYTES = 512 * 1024
    }
}
