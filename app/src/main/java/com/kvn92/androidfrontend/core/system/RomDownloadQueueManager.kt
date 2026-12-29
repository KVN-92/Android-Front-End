package com.kvn92.androidfrontend.core.system

import android.content.Context
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.DownloadQueueDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.entity.ConsoleEntity
import com.kvn92.androidfrontend.data.local.entity.DownloadQueueEntity
import com.kvn92.androidfrontend.data.local.entity.GameEntity
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.DownloadQueueItem
import com.kvn92.androidfrontend.data.model.DownloadQueuePolicy
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.GamePlayStatus
import com.kvn92.androidfrontend.data.model.GameStorageSource
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.androidfrontend.data.remote.impl.HttpRommClient
import com.kvn92.androidfrontend.data.remote.impl.RommJsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/**
 * Persisted sequential RomM download queue with HTTP Range pause/resume,
 * cancel cleanup, retry, and automatic recovery of interrupted transfers on restart.
 */
class RomDownloadQueueManager(
    @Suppress("unused") private val context: Context,
    private val scope: CoroutineScope,
    private val downloadQueueDao: DownloadQueueDao,
    private val consoleDao: ConsoleDao,
    private val gameDao: GameDao,
    private val consoleCatalog: BuiltInConsoleCatalog,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val appStorageManager: AppStorageManager,
    private val rommClient: HttpRommClient,
    private val onStatusMessage: (String) -> Unit
) {
    private val workerMutex = Mutex()
    private var workerJob: Job? = null

    @Volatile
    private var activeItemId: String? = null

    val queueItems: StateFlow<List<DownloadQueueItem>> = downloadQueueDao.observeAll()
        .map { list -> list.map(DownloadQueueEntity::toModel) }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    fun initialize() {
        scope.launch(Dispatchers.IO) {
            downloadQueueDao.resetInterruptedDownloads(System.currentTimeMillis())
            kickWorker()
        }
    }

    suspend fun enqueueGame(game: GameItem): Result<DownloadQueueItem> = runCatching {
        if (com.kvn92.androidfrontend.data.model.StressTestSafetyGuard.shouldBlock("rom_download:${game.displayTitle}")) {
            error("ROM downloads are disabled while the Stress Test is running.")
        }
        val rommRef = RommJsonParser.parseCloudRomUri(game.romUri)
            ?: error("${game.displayTitle} is not a RomM cloud game.")
        val prefs = preferencesDataSource.preferencesFlow.first()
        val target = appStorageManager.resolveDownloadTarget(
            primaryRomUri = prefs.romRootFolderUri,
            secondaryRomUri = prefs.secondaryRomFolderUri,
            target = prefs.romDownloadTarget
        ) ?: error("Grant storage access in Settings to use /ConsoleFrontEnd/ROMs, or select a custom ROM folder.")

        val item = upsertSingleEnqueue(
            game = game,
            rommRomId = rommRef.first,
            fileName = rommRef.second,
            targetFolderUri = target.first,
            storageSource = target.second
        )
        kickWorker()
        item
    }

    suspend fun enqueueGames(games: List<GameItem>): Result<Int> = runCatching {
        if (com.kvn92.androidfrontend.data.model.StressTestSafetyGuard.shouldBlock("rom_batch_download:${games.size}")) {
            error("ROM downloads are disabled while the Stress Test is running.")
        }
        if (games.isEmpty()) return@runCatching 0
        val prefs = preferencesDataSource.preferencesFlow.first()
        val target = appStorageManager.resolveDownloadTarget(
            primaryRomUri = prefs.romRootFolderUri,
            secondaryRomUri = prefs.secondaryRomFolderUri,
            target = prefs.romDownloadTarget
        ) ?: error("Grant storage access in Settings to use /ConsoleFrontEnd/ROMs, or select a custom ROM folder.")

        var addedOrQueued = 0
        for (game in games) {
            val rommRef = RommJsonParser.parseCloudRomUri(game.romUri) ?: continue
            val existing = downloadQueueDao.getById(game.id)?.toModel()
            if (existing?.status?.isActive == true) continue
            upsertSingleEnqueue(
                game = game,
                rommRomId = rommRef.first,
                fileName = rommRef.second,
                targetFolderUri = target.first,
                storageSource = target.second
            )
            addedOrQueued++
        }
        if (addedOrQueued > 0) {
            kickWorker()
        }
        addedOrQueued
    }

    private suspend fun upsertSingleEnqueue(
        game: GameItem,
        rommRomId: String,
        fileName: String,
        targetFolderUri: String,
        storageSource: String
    ): DownloadQueueItem {
        val now = System.currentTimeMillis()
        val existing = downloadQueueDao.getById(game.id)?.toModel()
        if (existing != null) {
            if (existing.status.isActive) return existing
            if (existing.status == DownloadQueueStatus.PAUSED || existing.status == DownloadQueueStatus.FAILED) {
                downloadQueueDao.updateStatus(
                    id = existing.id,
                    status = DownloadQueueStatus.QUEUED.name,
                    errorMessage = null,
                    updatedAtEpochMs = now
                )
                return existing.copy(
                    status = DownloadQueueStatus.QUEUED,
                    errorMessage = null,
                    updatedAtEpochMs = now
                )
            }
        }
        val entity = DownloadQueueEntity(
            id = game.id,
            gameId = game.id,
            rommRomId = rommRomId,
            consoleId = game.consoleId,
            title = game.displayTitle,
            fileName = fileName,
            targetFolderUri = targetFolderUri,
            storageSource = storageSource,
            partFilePath = null,
            downloadedUri = null,
            status = DownloadQueueStatus.QUEUED.name,
            bytesDownloaded = 0L,
            totalBytes = -1L,
            errorMessage = null,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        downloadQueueDao.upsert(entity)
        return entity.toModel()
    }

    suspend fun pause(itemId: String) {
        val now = System.currentTimeMillis()
        val existing = downloadQueueDao.getById(itemId)?.toModel() ?: return
        if (!existing.status.canPause) return
        downloadQueueDao.updateStatus(itemId, DownloadQueueStatus.PAUSED.name, null, now)
        if (activeItemId == itemId) {
            workerJob?.cancel()
            activeItemId = null
        }
        kickWorker()
    }

    suspend fun resume(itemId: String) {
        val existing = downloadQueueDao.getById(itemId)?.toModel() ?: return
        if (!existing.status.canResume && !existing.status.canRetry) return
        downloadQueueDao.updateStatus(
            id = itemId,
            status = DownloadQueueStatus.QUEUED.name,
            errorMessage = null,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        kickWorker()
    }

    suspend fun retry(itemId: String) = resume(itemId)

    suspend fun cancel(itemId: String) {
        val existing = downloadQueueDao.getById(itemId)?.toModel()
        downloadQueueDao.deleteById(itemId)
        if (activeItemId == itemId) {
            workerJob?.cancel()
            activeItemId = null
        }
        existing?.partFilePath?.let { path ->
            runCatching { File(path).delete() }
        }
        kickWorker()
    }

    suspend fun pauseAll() {
        val now = System.currentTimeMillis()
        val all = downloadQueueDao.getAllOnce().map(DownloadQueueEntity::toModel)
        for (item in all) {
            if (item.status.canPause) {
                downloadQueueDao.updateStatus(item.id, DownloadQueueStatus.PAUSED.name, null, now)
            }
        }
        workerJob?.cancel()
        activeItemId = null
    }

    suspend fun resumeAll() {
        val now = System.currentTimeMillis()
        val all = downloadQueueDao.getAllOnce().map(DownloadQueueEntity::toModel)
        var resumed = false
        for (item in all) {
            if (item.status == DownloadQueueStatus.PAUSED || item.status == DownloadQueueStatus.FAILED) {
                downloadQueueDao.updateStatus(item.id, DownloadQueueStatus.QUEUED.name, null, now)
                resumed = true
            }
        }
        if (resumed) {
            kickWorker()
        }
    }

    suspend fun clearFinished() {
        downloadQueueDao.deleteByStatuses(
            listOf(DownloadQueueStatus.COMPLETED.name, DownloadQueueStatus.CANCELLED.name)
        )
    }

    suspend fun cancelActiveAndQueued() {
        val all = downloadQueueDao.getAllOnce().map(DownloadQueueEntity::toModel)
        val targets = all.filter {
            it.status == DownloadQueueStatus.DOWNLOADING ||
                it.status == DownloadQueueStatus.QUEUED ||
                it.status == DownloadQueueStatus.PAUSED
        }
        workerJob?.cancel()
        activeItemId = null
        targets.forEach { item ->
            downloadQueueDao.deleteById(item.id)
            item.partFilePath?.let { path ->
                runCatching { File(path).delete() }
            }
        }
    }

    private fun kickWorker() {
        scope.launch(Dispatchers.IO) {
            workerMutex.withLock {
                if (workerJob?.isActive == true) return@withLock
                workerJob = scope.launch(Dispatchers.IO) {
                    runWorkerLoop()
                }
            }
        }
    }

    private suspend fun runWorkerLoop() {
        while (true) {
            val allItems = downloadQueueDao.getAllOnce().map(DownloadQueueEntity::toModel)
            val next = DownloadQueuePolicy.selectNextQueued(allItems) ?: break

            activeItemId = next.id
            downloadQueueDao.updateStatus(
                id = next.id,
                status = DownloadQueueStatus.DOWNLOADING.name,
                errorMessage = null,
                updatedAtEpochMs = System.currentTimeMillis()
            )

            var lastDbUpdateMs = 0L
            var lastDbPct = -1

            try {
                val result = rommClient.downloadRomResumable(
                    romId = next.rommRomId,
                    targetFolderUri = next.targetFolderUri,
                    existingPartFilePath = next.partFilePath,
                    onProgress = { bytes, total, partPath ->
                        val now = System.currentTimeMillis()
                        val pct = if (total > 0L) ((bytes * 100L) / total).toInt() else -1
                        if (now - lastDbUpdateMs >= 450L || (pct >= 0 && pct - lastDbPct >= 2) || lastDbUpdateMs == 0L) {
                            lastDbUpdateMs = now
                            lastDbPct = pct
                            downloadQueueDao.updateProgress(
                                id = next.id,
                                bytesDownloaded = bytes,
                                totalBytes = total,
                                partFilePath = partPath,
                                updatedAtEpochMs = now
                            )
                        }
                    }
                )

                val doneNow = System.currentTimeMillis()
                result.onSuccess { downloaded ->
                    val cloudGame = gameDao.getById(next.gameId)
                    val allExisting = gameDao.getAllOnce()
                    val folderSlug = consoleCatalog.esdeFolderForConsoleId(next.consoleId)
                    val localGameId = RomFilenameParser.stableGameId(next.consoleId, "$folderSlug/${next.fileName}")
                    val existingLocal = allExisting.firstOrNull {
                        !it.id.startsWith("romm_") &&
                            (it.romUri == downloaded.localUri || it.id == localGameId)
                    }
                    val targetLocalId = existingLocal?.id ?: localGameId
                    val localEntity = GameEntity(
                        id = targetLocalId,
                        consoleId = next.consoleId,
                        title = existingLocal?.title ?: cloudGame?.title ?: next.title,
                        romUri = downloaded.localUri,
                        boxArtUrl = existingLocal?.boxArtUrl ?: cloudGame?.boxArtUrl,
                        heroArtUrl = existingLocal?.heroArtUrl ?: cloudGame?.heroArtUrl,
                        description = existingLocal?.description?.takeIf { it.isNotBlank() }
                            ?: cloudGame?.description?.takeIf { !it.startsWith("Hosted on RomM") }
                            ?: "${next.title} • ${next.fileName}",
                        releaseYear = existingLocal?.releaseYear ?: cloudGame?.releaseYear,
                        lastPlayedEpochMs = existingLocal?.lastPlayedEpochMs,
                        playTimeMinutes = existingLocal?.playTimeMinutes ?: 0,
                        isFavorite = existingLocal?.isFavorite ?: false,
                        customTitle = existingLocal?.customTitle,
                        isHidden = existingLocal?.isHidden ?: false,
                        overrideEmulatorProfileId = existingLocal?.overrideEmulatorProfileId,
                        overrideRetroArchCore = existingLocal?.overrideRetroArchCore,
                        discUrisJson = existingLocal?.discUrisJson ?: "[]",
                        raGameIdOverride = existingLocal?.raGameIdOverride,
                        guideUriOverride = existingLocal?.guideUriOverride,
                        guideBookmarkPage = existingLocal?.guideBookmarkPage ?: 0,
                        notes = existingLocal?.notes.orEmpty(),
                        clearLogoUrl = existingLocal?.clearLogoUrl ?: cloudGame?.clearLogoUrl,
                        screenshotUrl = existingLocal?.screenshotUrl ?: cloudGame?.screenshotUrl,
                        videoUriOverride = existingLocal?.videoUriOverride,
                        videoPreviewUrl = existingLocal?.videoPreviewUrl ?: cloudGame?.videoPreviewUrl,
                        storageSource = next.storageSource,
                        isStorageOffline = false,
                        romMd5Hash = existingLocal?.romMd5Hash,
                        developer = existingLocal?.developer ?: cloudGame?.developer,
                        publisher = existingLocal?.publisher ?: cloudGame?.publisher,
                        genre = existingLocal?.genre ?: cloudGame?.genre,
                        players = existingLocal?.players ?: cloudGame?.players,
                        rating = existingLocal?.rating ?: cloudGame?.rating,
                        metacriticScore = existingLocal?.metacriticScore ?: cloudGame?.metacriticScore,
                        playStatus = existingLocal?.playStatus ?: GamePlayStatus.NONE.name
                    )
                    gameDao.upsertAll(listOf(localEntity))

                    val currentLocalBox = existingLocal?.boxArtUrl
                    if (currentLocalBox.isNullOrBlank() ||
                        LibraryQueryEngine.isRemoteHttpUrl(currentLocalBox)
                    ) {
                        val heroArt = localEntity.heroArtUrl
                        val rommId = next.rommRomId
                        val consoleId = next.consoleId
                        val dlFileName = next.fileName
                        val dlTitle = next.title
                        scope.launch(Dispatchers.IO) {
                            val highResUri = rommClient.cacheHighResCoverForRom(
                                romId = rommId,
                                consoleId = consoleId,
                                fileName = dlFileName,
                                title = dlTitle
                            )
                            if (highResUri != null) {
                                gameDao.updateArtwork(targetLocalId, highResUri, heroArt)
                            }
                        }
                    }

                    val localConsoleCount = gameDao.getAllOnce().count {
                        it.consoleId == next.consoleId &&
                            it.romUri?.startsWith("romm://") != true &&
                            it.storageSource != GameStorageSource.CLOUD
                    }
                    val existingConsole = consoleDao.getAllOnce().firstOrNull { it.id == next.consoleId }
                    val specInfo = consoleCatalog.getSpecById(next.consoleId)?.info
                    val consoleEntity = if (specInfo != null) {
                        ConsoleEntity(
                            id = specInfo.id,
                            name = specInfo.name,
                            shortName = specInfo.shortName,
                            releaseYear = specInfo.releaseYear,
                            manufacturer = specInfo.manufacturer,
                            bio = specInfo.bio,
                            photoUrl = existingConsole?.photoUrl ?: specInfo.photoUrl,
                            logoUrl = null,
                            romFolderUri = existingConsole?.romFolderUri,
                            gameCount = localConsoleCount
                        )
                    } else {
                        existingConsole?.copy(gameCount = localConsoleCount)
                    }
                    if (consoleEntity != null) {
                        consoleDao.upsertAll(listOf(consoleEntity))
                    }

                    downloadQueueDao.markCompleted(
                        id = next.id,
                        downloadedUri = downloaded.localUri,
                        bytesDownloaded = downloaded.totalBytes,
                        totalBytes = downloaded.totalBytes,
                        updatedAtEpochMs = doneNow
                    )
                    onStatusMessage("Downloaded ${next.title} to Library.")
                }.onFailure { err ->
                    val current = downloadQueueDao.getById(next.id)?.toModel()
                    if (current != null && current.status != DownloadQueueStatus.PAUSED) {
                        downloadQueueDao.updateStatus(
                            id = next.id,
                            status = DownloadQueueStatus.FAILED.name,
                            errorMessage = err.message ?: "Download failed.",
                            updatedAtEpochMs = doneNow
                        )
                        onStatusMessage("Failed to download ${next.title}.")
                    }
                }
            } catch (cancel: CancellationException) {
                val current = downloadQueueDao.getById(next.id)?.toModel()
                if (current != null && current.status == DownloadQueueStatus.DOWNLOADING) {
                    downloadQueueDao.updateStatus(
                        id = next.id,
                        status = DownloadQueueStatus.PAUSED.name,
                        errorMessage = null,
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                }
                activeItemId = null
                throw cancel
            } finally {
                if (activeItemId == next.id) {
                    activeItemId = null
                }
            }
        }
    }
}
