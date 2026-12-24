package com.kvn92.androidfrontend.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kvn92.androidfrontend.data.local.entity.AppShortcutEntity
import com.kvn92.androidfrontend.data.local.entity.CollectionEntity
import com.kvn92.androidfrontend.data.local.entity.CollectionItemEntity
import com.kvn92.androidfrontend.data.local.entity.ConsoleEntity
import com.kvn92.androidfrontend.data.local.entity.EmulatorProfileEntity
import com.kvn92.androidfrontend.data.local.entity.GameEntity
import com.kvn92.androidfrontend.data.local.entity.StreamShortcutEntity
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

    @Query("DELETE FROM consoles")
    suspend fun deleteAll()
}

@Dao
interface GameDao {
    @Query("SELECT * FROM games ORDER BY lastPlayedEpochMs DESC, title ASC")
    fun observeAll(): Flow<List<GameEntity>>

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

    @Query("DELETE FROM games WHERE id NOT IN (:keepIds)")
    suspend fun deleteNotIn(keepIds: List<String>)

    @Query("DELETE FROM games")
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

    @Query("SELECT * FROM stream_shortcuts ORDER BY isInstalled DESC, label ASC")
    fun observeStreamShortcuts(): Flow<List<StreamShortcutEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStreamShortcuts(shortcuts: List<StreamShortcutEntity>)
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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: CollectionItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<CollectionItemEntity>)

    @Query("DELETE FROM collection_items WHERE collectionId = :collectionId AND itemKey = :itemKey")
    suspend fun deleteItem(collectionId: String, itemKey: String)

    @Query("DELETE FROM collection_items WHERE collectionId = :collectionId")
    suspend fun deleteItemsForCollection(collectionId: String)
}
