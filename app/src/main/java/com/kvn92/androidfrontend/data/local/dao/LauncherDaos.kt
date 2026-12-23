package com.kvn92.androidfrontend.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kvn92.androidfrontend.data.local.entity.AppShortcutEntity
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

    @Query("UPDATE games SET lastPlayedEpochMs = :timestampMs WHERE id = :gameId")
    suspend fun recordLaunched(gameId: String, timestampMs: Long)

    @Query("UPDATE games SET playTimeMinutes = playTimeMinutes + :deltaMinutes, lastPlayedEpochMs = :timestampMs WHERE id = :gameId")
    suspend fun addPlayTime(gameId: String, deltaMinutes: Int, timestampMs: Long)

    @Query("UPDATE games SET boxArtUrl = :boxArtUrl, heroArtUrl = :heroArtUrl WHERE id = :gameId")
    suspend fun updateArtwork(gameId: String, boxArtUrl: String?, heroArtUrl: String?)

    @Query("UPDATE games SET romUri = :romUri WHERE id = :gameId")
    suspend fun updateRomUri(gameId: String, romUri: String?)

    @Query("UPDATE games SET isFavorite = :isFavorite, playTimeMinutes = :playTimeMinutes, lastPlayedEpochMs = :lastPlayedEpochMs WHERE id = :gameId")
    suspend fun restoreUserProgress(
        gameId: String,
        isFavorite: Boolean,
        playTimeMinutes: Int,
        lastPlayedEpochMs: Long?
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

    @Query("SELECT * FROM emulator_profiles WHERE consoleId = :consoleId ORDER BY isDefault DESC, displayName ASC")
    suspend fun getByConsole(consoleId: String): List<EmulatorProfileEntity>

    @Query("UPDATE emulator_profiles SET isDefault = CASE WHEN id = :profileId THEN 1 ELSE 0 END WHERE consoleId = :consoleId")
    suspend fun setDefaultForConsole(consoleId: String, profileId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(profiles: List<EmulatorProfileEntity>)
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

    @Query("SELECT * FROM stream_shortcuts ORDER BY isInstalled DESC, label ASC")
    fun observeStreamShortcuts(): Flow<List<StreamShortcutEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStreamShortcuts(shortcuts: List<StreamShortcutEntity>)
}
