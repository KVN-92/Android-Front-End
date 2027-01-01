package com.kvn92.arcds.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kvn92.arcds.data.local.entity.AppShortcutEntity
import com.kvn92.arcds.data.local.entity.CollectionEntity
import com.kvn92.arcds.data.local.entity.CollectionItemEntity
import com.kvn92.arcds.data.local.entity.ConsoleEntity
import com.kvn92.arcds.data.local.entity.DownloadQueueEntity
import com.kvn92.arcds.data.local.entity.EmulatorProfileEntity
import com.kvn92.arcds.data.local.entity.GameEntity
import com.kvn92.arcds.data.local.entity.RaCacheEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ConsoleDao {
    @Query("SELECT * FROM consoles ORDER BY releaseYear ASC, name ASC")
    fun observeAll(): Flow<List<ConsoleEntity>>

    @Query("SELECT * FROM consoles")
    suspend fun getAllOnce(): List<ConsoleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(consoles: List<ConsoleEntity>)

    @Query("DELETE FROM consoles WHERE id NOT IN (:keepIds)")
    suspend fun deleteNotIn(keepIds: List<String>)

    @Query("DELETE FROM consoles WHERE id IN (:ids)")
    suspend fun deleteByIdsChunk(ids: List<String>)

    @Query("DELETE FROM consoles")
    suspend fun deleteAll()
}

@Dao
interface GameDao {
    @Query("SELECT * FROM games ORDER BY lastPlayedEpochMs DESC, title ASC")
    fun observeAll(): Flow<List<GameEntity>>

    @Query(
        "SELECT * FROM games " +
            "WHERE (romUri IS NULL OR romUri NOT LIKE 'romm://%') " +
            "AND storageSource != 'CLOUD' " +
            "ORDER BY lastPlayedEpochMs DESC, title ASC"
    )
    fun observeLocalOnly(): Flow<List<GameEntity>>

    @Query(
        "SELECT id, consoleId, title, romUri, boxArtUrl, heroArtUrl, " +
            "'' AS description, releaseYear, lastPlayedEpochMs, " +
            "playTimeMinutes, isFavorite, customTitle, isHidden, overrideEmulatorProfileId, " +
            "overrideRetroArchCore, discUrisJson, raGameIdOverride, NULL AS guideUriOverride, " +
            "guideBookmarkPage, '' AS notes, clearLogoUrl, screenshotUrl, box3dArtUrl, spineArtUrl, " +
            "boxBackArtUrl, boxFullArtUrl, cartDiscArtUrl, titleScreenUrl, bannerArtUrl, launchboxDbId, " +
            "NULL AS videoUriOverride, " +
            "NULL AS videoPreviewUrl, storageSource, isStorageOffline, NULL AS romMd5Hash, " +
            "NULL AS developer, NULL AS publisher, genre, NULL AS players, rating, metacriticScore, playStatus " +
            "FROM games " +
            "WHERE (romUri IS NULL OR romUri NOT LIKE 'romm://%') " +
            "AND storageSource != 'CLOUD' " +
            "ORDER BY lastPlayedEpochMs DESC, title ASC"
    )
    fun observeLocalCatalogSlim(): Flow<List<GameEntity>>

    @Query(
        "SELECT id, consoleId, title, romUri, boxArtUrl, heroArtUrl, " +
            "'' AS description, releaseYear, lastPlayedEpochMs, " +
            "playTimeMinutes, isFavorite, customTitle, isHidden, overrideEmulatorProfileId, " +
            "overrideRetroArchCore, discUrisJson, raGameIdOverride, NULL AS guideUriOverride, " +
            "guideBookmarkPage, '' AS notes, clearLogoUrl, screenshotUrl, box3dArtUrl, spineArtUrl, " +
            "boxBackArtUrl, boxFullArtUrl, cartDiscArtUrl, titleScreenUrl, bannerArtUrl, launchboxDbId, " +
            "NULL AS videoUriOverride, " +
            "NULL AS videoPreviewUrl, storageSource, isStorageOffline, NULL AS romMd5Hash, " +
            "NULL AS developer, NULL AS publisher, genre, NULL AS players, rating, metacriticScore, playStatus " +
            "FROM games " +
            "WHERE (romUri IS NULL OR romUri NOT LIKE 'romm://%') " +
            "AND storageSource != 'CLOUD' " +
            "ORDER BY lastPlayedEpochMs DESC, title ASC"
    )
    suspend fun getLocalCatalogSlimOnce(): List<GameEntity>

    @Query("SELECT COUNT(*) FROM games")
    suspend fun countAllGamesOnce(): Int

    @Query(
        "SELECT * FROM games " +
            "WHERE (romUri IS NULL OR romUri NOT LIKE 'romm://%') " +
            "AND storageSource != 'CLOUD'"
    )
    suspend fun getLocalOnlyOnce(): List<GameEntity>

    @Query(
        "SELECT id, consoleId, title, romUri, boxArtUrl, heroArtUrl, " +
            "SUBSTR(description, 1, 2000) AS description, releaseYear, lastPlayedEpochMs, " +
            "playTimeMinutes, isFavorite, customTitle, isHidden, overrideEmulatorProfileId, " +
            "overrideRetroArchCore, discUrisJson, raGameIdOverride, guideUriOverride, " +
            "guideBookmarkPage, '' AS notes, clearLogoUrl, screenshotUrl, box3dArtUrl, spineArtUrl, " +
            "boxBackArtUrl, boxFullArtUrl, cartDiscArtUrl, titleScreenUrl, bannerArtUrl, launchboxDbId, " +
            "videoUriOverride, " +
            "videoPreviewUrl, storageSource, isStorageOffline, romMd5Hash, developer, publisher, " +
            "genre, players, rating, metacriticScore, playStatus " +
            "FROM games " +
            "WHERE (romUri LIKE 'romm://%' OR storageSource = 'CLOUD') AND isHidden = 0"
    )
    fun observeCloudForRomm(): Flow<List<GameEntity>>

    @Query(
        "SELECT COUNT(*) FROM games " +
            "WHERE isHidden = 0 AND (romUri IS NULL OR romUri NOT LIKE 'romm://%') AND storageSource != 'CLOUD'"
    )
    fun observeVisibleLocalCount(): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM games " +
            "WHERE isHidden = 0 AND (romUri LIKE 'romm://%' OR storageSource = 'CLOUD')"
    )
    fun observeVisibleCloudCount(): Flow<Int>

    @Query("SELECT * FROM games WHERE id IN (:ids)")
    suspend fun getByIdsOnce(ids: List<String>): List<GameEntity>

    @Query("SELECT * FROM games WHERE consoleId = :consoleId ORDER BY title ASC")
    fun observeByConsole(consoleId: String): Flow<List<GameEntity>>

    @Query("SELECT * FROM games")
    suspend fun getAllOnce(): List<GameEntity>

    @Query("SELECT * FROM games WHERE id = :gameId LIMIT 1")
    suspend fun getById(gameId: String): GameEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(games: List<GameEntity>)

    @Query("UPDATE games SET isFavorite = :isFavorite WHERE id = :gameId")
    suspend fun setFavorite(gameId: String, isFavorite: Boolean)

    @Query("UPDATE games SET isHidden = :isHidden WHERE id = :gameId")
    suspend fun setHidden(gameId: String, isHidden: Boolean)

    @Query("UPDATE games SET customTitle = :customTitle WHERE id = :gameId")
    suspend fun setCustomTitle(gameId: String, customTitle: String?)

    @Query("UPDATE games SET overrideEmulatorProfileId = :profileId, overrideRetroArchCore = :retroArchCore WHERE id = :gameId")
    suspend fun setEmulatorOverride(gameId: String, profileId: String?, retroArchCore: String?)

    @Query("UPDATE games SET raGameIdOverride = :raGameId WHERE id = :gameId")
    suspend fun setRaGameIdOverride(gameId: String, raGameId: String?)

    @Query("UPDATE games SET romMd5Hash = :md5Hash WHERE id = :gameId")
    suspend fun setRomMd5Hash(gameId: String, md5Hash: String?)

    @Query("UPDATE games SET guideUriOverride = :guideUri, guideBookmarkPage = :bookmarkPage WHERE id = :gameId")
    suspend fun setGuideOverride(gameId: String, guideUri: String?, bookmarkPage: Int)

    @Query("UPDATE games SET guideBookmarkPage = :bookmarkPage WHERE id = :gameId")
    suspend fun setGuideBookmark(gameId: String, bookmarkPage: Int)

    @Query("UPDATE games SET notes = :notes WHERE id = :gameId")
    suspend fun setNotes(gameId: String, notes: String)

    @Query("UPDATE games SET lastPlayedEpochMs = :timestampMs WHERE id = :gameId")
    suspend fun recordLaunched(gameId: String, timestampMs: Long)

    @Query("UPDATE games SET playTimeMinutes = playTimeMinutes + :deltaMinutes, lastPlayedEpochMs = :timestampMs WHERE id = :gameId")
    suspend fun addPlayTime(gameId: String, deltaMinutes: Int, timestampMs: Long)

    @Query("UPDATE games SET boxArtUrl = :boxArtUrl, heroArtUrl = :heroArtUrl WHERE id = :gameId")
    suspend fun updateArtwork(gameId: String, boxArtUrl: String?, heroArtUrl: String?)

    @Query(
        "UPDATE games SET boxArtUrl = :boxArtUrl, heroArtUrl = :heroArtUrl, " +
            "clearLogoUrl = :clearLogoUrl, screenshotUrl = :screenshotUrl WHERE id = :gameId"
    )
    suspend fun updateExtendedArtwork(
        gameId: String,
        boxArtUrl: String?,
        heroArtUrl: String?,
        clearLogoUrl: String?,
        screenshotUrl: String?
    )

    @Query("UPDATE games SET videoUriOverride = :videoUri WHERE id = :gameId")
    suspend fun setVideoOverride(gameId: String, videoUri: String?)

    @Query("UPDATE games SET romUri = :romUri WHERE id = :gameId")
    suspend fun updateRomUri(gameId: String, romUri: String?)

    @Query("UPDATE games SET romUri = :romUri, storageSource = :storageSource, isStorageOffline = :isStorageOffline WHERE id = :gameId")
    suspend fun updateRomLocation(gameId: String, romUri: String?, storageSource: String, isStorageOffline: Boolean)

    @Query("UPDATE games SET isFavorite = :isFavorite, playTimeMinutes = :playTimeMinutes, lastPlayedEpochMs = :lastPlayedEpochMs WHERE id = :gameId")
    suspend fun restoreUserProgress(
        gameId: String,
        isFavorite: Boolean,
        playTimeMinutes: Int,
        lastPlayedEpochMs: Long?
    )

    @Query(
        "UPDATE games SET customTitle = :customTitle, isHidden = :isHidden, " +
            "overrideEmulatorProfileId = :overrideEmulatorProfileId, " +
            "overrideRetroArchCore = :overrideRetroArchCore, " +
            "raGameIdOverride = :raGameIdOverride, notes = :notes " +
            "WHERE id = :gameId"
    )
    suspend fun restorePass4Metadata(
        gameId: String,
        customTitle: String?,
        isHidden: Boolean,
        overrideEmulatorProfileId: String?,
        overrideRetroArchCore: String?,
        raGameIdOverride: String?,
        notes: String
    )

    @Query("UPDATE games SET playStatus = :playStatus WHERE id = :gameId")
    suspend fun setPlayStatus(gameId: String, playStatus: String)

    @Query(
        "UPDATE games SET boxArtUrl = :boxArtUrl, heroArtUrl = :heroArtUrl, " +
            "clearLogoUrl = :clearLogoUrl, screenshotUrl = :screenshotUrl, " +
            "box3dArtUrl = COALESCE(:box3dArtUrl, box3dArtUrl), " +
            "spineArtUrl = COALESCE(:spineArtUrl, spineArtUrl), " +
            "boxBackArtUrl = COALESCE(:boxBackArtUrl, boxBackArtUrl), " +
            "boxFullArtUrl = COALESCE(:boxFullArtUrl, boxFullArtUrl), " +
            "cartDiscArtUrl = COALESCE(:cartDiscArtUrl, cartDiscArtUrl), " +
            "titleScreenUrl = COALESCE(:titleScreenUrl, titleScreenUrl), " +
            "bannerArtUrl = COALESCE(:bannerArtUrl, bannerArtUrl), " +
            "launchboxDbId = COALESCE(:launchboxDbId, launchboxDbId), " +
            "videoPreviewUrl = COALESCE(:videoPreviewUrl, videoPreviewUrl), " +
            "description = :description, releaseYear = :releaseYear, " +
            "developer = :developer, publisher = :publisher, " +
            "genre = :genre, players = :players, rating = :rating, " +
            "metacriticScore = COALESCE(:metacriticScore, metacriticScore) " +
            "WHERE id = :gameId"
    )
    suspend fun updateScrapedArtworkAndMetadata(
        gameId: String,
        boxArtUrl: String?,
        heroArtUrl: String?,
        clearLogoUrl: String?,
        screenshotUrl: String?,
        description: String,
        releaseYear: Int?,
        developer: String?,
        publisher: String?,
        genre: String?,
        players: String?,
        rating: Float?,
        videoPreviewUrl: String? = null,
        metacriticScore: Int? = null,
        box3dArtUrl: String? = null,
        spineArtUrl: String? = null,
        boxBackArtUrl: String? = null,
        boxFullArtUrl: String? = null,
        cartDiscArtUrl: String? = null,
        titleScreenUrl: String? = null,
        bannerArtUrl: String? = null,
        launchboxDbId: Int? = null
    )

    @Query(
        "UPDATE games SET playStatus = :playStatus, " +
            "developer = COALESCE(:developer, developer), " +
            "publisher = COALESCE(:publisher, publisher), " +
            "genre = COALESCE(:genre, genre), " +
            "players = COALESCE(:players, players), " +
            "rating = COALESCE(:rating, rating) " +
            "WHERE id = :gameId"
    )
    suspend fun restoreExtendedMetadata(
        gameId: String,
        playStatus: String,
        developer: String?,
        publisher: String?,
        genre: String?,
        players: String?,
        rating: Float?
    )

    @Query("SELECT * FROM games WHERE consoleId = :consoleId")
    suspend fun getByConsoleOnce(consoleId: String): List<GameEntity>

    @Query("SELECT id FROM games WHERE romUri LIKE 'romm://%' OR storageSource = 'CLOUD'")
    suspend fun getAllCloudGameIds(): List<String>

    @Query("DELETE FROM games WHERE id IN (:ids)")
    suspend fun deleteByIdsChunk(ids: List<String>)

    @Query("DELETE FROM games WHERE romUri LIKE 'romm://%' OR storageSource = 'CLOUD'")
    suspend fun deleteAllCloudGames()

    @Query("DELETE FROM games WHERE (romUri LIKE 'romm://%' OR storageSource = 'CLOUD') AND id NOT IN (:keepIds)")
    suspend fun deleteCloudGamesNotIn(keepIds: List<String>)

    @Query("DELETE FROM games WHERE id NOT IN (:keepIds)")
    suspend fun deleteNotIn(keepIds: List<String>)

    @Query("DELETE FROM games")
    suspend fun deleteAll()
}

@Dao
interface DownloadQueueDao {
    @Query(
        "SELECT * FROM download_queue ORDER BY " +
            "CASE status " +
            "WHEN 'DOWNLOADING' THEN 0 " +
            "WHEN 'QUEUED' THEN 1 " +
            "WHEN 'PAUSED' THEN 2 " +
            "WHEN 'FAILED' THEN 3 " +
            "WHEN 'COMPLETED' THEN 4 " +
            "ELSE 5 END, " +
            "createdAtEpochMs ASC"
    )
    fun observeAll(): Flow<List<DownloadQueueEntity>>

    @Query("SELECT * FROM download_queue ORDER BY createdAtEpochMs ASC")
    suspend fun getAllOnce(): List<DownloadQueueEntity>

    @Query("SELECT * FROM download_queue WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadQueueEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: DownloadQueueEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<DownloadQueueEntity>)

    @Query(
        "UPDATE download_queue SET bytesDownloaded = :bytesDownloaded, totalBytes = :totalBytes, " +
            "partFilePath = :partFilePath, updatedAtEpochMs = :updatedAtEpochMs WHERE id = :id"
    )
    suspend fun updateProgress(
        id: String,
        bytesDownloaded: Long,
        totalBytes: Long,
        partFilePath: String?,
        updatedAtEpochMs: Long
    )

    @Query(
        "UPDATE download_queue SET status = :status, errorMessage = :errorMessage, " +
            "updatedAtEpochMs = :updatedAtEpochMs WHERE id = :id"
    )
    suspend fun updateStatus(
        id: String,
        status: String,
        errorMessage: String?,
        updatedAtEpochMs: Long
    )

    @Query(
        "UPDATE download_queue SET status = 'COMPLETED', downloadedUri = :downloadedUri, " +
            "bytesDownloaded = :bytesDownloaded, totalBytes = :totalBytes, " +
            "partFilePath = NULL, errorMessage = NULL, updatedAtEpochMs = :updatedAtEpochMs WHERE id = :id"
    )
    suspend fun markCompleted(
        id: String,
        downloadedUri: String,
        bytesDownloaded: Long,
        totalBytes: Long,
        updatedAtEpochMs: Long
    )

    @Query("UPDATE download_queue SET status = 'QUEUED', updatedAtEpochMs = :updatedAtEpochMs WHERE status = 'DOWNLOADING'")
    suspend fun resetInterruptedDownloads(updatedAtEpochMs: Long)

    @Query("DELETE FROM download_queue WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM download_queue WHERE status IN (:statuses)")
    suspend fun deleteByStatuses(statuses: List<String>)
}

@Dao
interface RaCacheDao {
    @Query("SELECT * FROM ra_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun get(cacheKey: String): RaCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: RaCacheEntity)

    @Query("DELETE FROM ra_cache WHERE cacheKey LIKE :prefix || '%'")
    suspend fun deleteByPrefix(prefix: String)

    @Query("DELETE FROM ra_cache")
    suspend fun deleteAll()
}

@Dao
interface EmulatorProfileDao {
    @Query("SELECT * FROM emulator_profiles ORDER BY consoleId ASC, displayName ASC")
    fun observeAll(): Flow<List<EmulatorProfileEntity>>

    @Query("SELECT * FROM emulator_profiles")
    suspend fun getAllOnce(): List<EmulatorProfileEntity>

    @Query("SELECT * FROM emulator_profiles WHERE isCustom = 1")
    suspend fun getCustomProfilesOnce(): List<EmulatorProfileEntity>

    @Query("SELECT * FROM emulator_profiles WHERE consoleId = :consoleId ORDER BY isDefault DESC, displayName ASC")
    suspend fun getByConsole(consoleId: String): List<EmulatorProfileEntity>

    @Query("UPDATE emulator_profiles SET isDefault = CASE WHEN id = :profileId THEN 1 ELSE 0 END WHERE consoleId = :consoleId")
    suspend fun setDefaultForConsole(consoleId: String, profileId: String)

    @Query("UPDATE emulator_profiles SET preferredLaunchScreen = :preferredScreen WHERE id = :profileId")
    suspend fun setPreferredLaunchScreen(profileId: String, preferredScreen: String?)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: EmulatorProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(profiles: List<EmulatorProfileEntity>)

    @Query("DELETE FROM emulator_profiles WHERE id = :profileId")
    suspend fun deleteById(profileId: String)
}

@Dao
interface ShortcutDao {
    @Query("SELECT * FROM app_shortcuts ORDER BY lastLaunchedEpochMs DESC, label ASC")
    fun observeAppShortcuts(): Flow<List<AppShortcutEntity>>

    @Query("SELECT * FROM app_shortcuts")
    suspend fun getAppShortcutsOnce(): List<AppShortcutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppShortcut(shortcut: AppShortcutEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppShortcuts(shortcuts: List<AppShortcutEntity>)

    @Query("UPDATE app_shortcuts SET lastLaunchedEpochMs = :timestampMs WHERE packageName = :packageName")
    suspend fun recordAppLaunch(packageName: String, timestampMs: Long)

    @Query("UPDATE app_shortcuts SET isPinnedToHome = :pinned WHERE packageName = :packageName")
    suspend fun setPinnedToHome(packageName: String, pinned: Boolean)

    @Query("UPDATE app_shortcuts SET playTimeMinutes = playTimeMinutes + :deltaMinutes, lastLaunchedEpochMs = :timestampMs WHERE packageName = :packageName")
    suspend fun addAppPlayTime(packageName: String, deltaMinutes: Int, timestampMs: Long)

    @Query("UPDATE app_shortcuts SET preferredLaunchScreen = :preferredScreen WHERE packageName = :packageName")
    suspend fun setPreferredLaunchScreen(packageName: String, preferredScreen: String?)

    @Query("UPDATE app_shortcuts SET customCategory = :category WHERE packageName = :packageName")
    suspend fun setCustomCategory(packageName: String, category: String?)
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY isPinnedToHome DESC, createdAtEpochMs ASC, name ASC")
    fun observeCollections(): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM collection_items ORDER BY addedAtEpochMs ASC")
    fun observeAllItems(): Flow<List<CollectionItemEntity>>

    @Query("SELECT * FROM collections ORDER BY createdAtEpochMs ASC, name ASC")
    suspend fun getCollectionsOnce(): List<CollectionEntity>

    @Query("SELECT * FROM collection_items")
    suspend fun getAllItemsOnce(): List<CollectionItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCollection(collection: CollectionEntity)

    @Query("DELETE FROM collections WHERE id = :collectionId")
    suspend fun deleteCollection(collectionId: String)

    @Query("UPDATE collections SET isPinnedToHome = :pinned WHERE id = :collectionId")
    suspend fun setPinnedToHome(collectionId: String, pinned: Boolean)

    @Query("UPDATE collections SET name = :newName WHERE id = :collectionId")
    suspend fun renameCollection(collectionId: String, newName: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: CollectionItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<CollectionItemEntity>)

    @Query("DELETE FROM collection_items WHERE collectionId = :collectionId AND itemKey = :itemKey")
    suspend fun deleteItem(collectionId: String, itemKey: String)

    @Query("DELETE FROM collection_items WHERE collectionId = :collectionId")
    suspend fun deleteItemsForCollection(collectionId: String)
}

suspend fun ConsoleDao.deleteByIds(ids: List<String>) {
    ids.chunked(500).forEach { chunk ->
        if (chunk.isNotEmpty()) deleteByIdsChunk(chunk)
    }
}

suspend fun GameDao.deleteByIds(ids: List<String>) {
    ids.chunked(500).forEach { chunk ->
        if (chunk.isNotEmpty()) deleteByIdsChunk(chunk)
    }
}

suspend fun GameDao.deleteCloudGamesExcept(keepIds: Set<String>) {
    val stale = getAllCloudGameIds().filter { it !in keepIds }
    if (stale.isNotEmpty()) {
        deleteByIds(stale)
    }
}
