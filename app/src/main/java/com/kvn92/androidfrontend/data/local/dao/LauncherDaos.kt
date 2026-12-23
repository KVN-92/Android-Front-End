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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(consoles: List<ConsoleEntity>)
}

@Dao
interface GameDao {
    @Query("SELECT * FROM games ORDER BY lastPlayedEpochMs DESC, title ASC")
    fun observeAll(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE consoleId = :consoleId ORDER BY title ASC")
    fun observeByConsole(consoleId: String): Flow<List<GameEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(games: List<GameEntity>)

    @Query("UPDATE games SET isFavorite = :isFavorite WHERE id = :gameId")
    suspend fun setFavorite(gameId: String, isFavorite: Boolean)

    @Query("UPDATE games SET lastPlayedEpochMs = :timestampMs WHERE id = :gameId")
    suspend fun recordLaunched(gameId: String, timestampMs: Long)
}

@Dao
interface EmulatorProfileDao {
    @Query("SELECT * FROM emulator_profiles ORDER BY consoleId ASC, displayName ASC")
    fun observeAll(): Flow<List<EmulatorProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(profiles: List<EmulatorProfileEntity>)
}

@Dao
interface ShortcutDao {
    @Query("SELECT * FROM app_shortcuts ORDER BY lastLaunchedEpochMs DESC, label ASC")
    fun observeAppShortcuts(): Flow<List<AppShortcutEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppShortcut(shortcut: AppShortcutEntity)

    @Query("UPDATE app_shortcuts SET lastLaunchedEpochMs = :timestampMs WHERE packageName = :packageName")
    suspend fun recordAppLaunch(packageName: String, timestampMs: Long)

    @Query("SELECT * FROM stream_shortcuts ORDER BY isInstalled DESC, label ASC")
    fun observeStreamShortcuts(): Flow<List<StreamShortcutEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStreamShortcuts(shortcuts: List<StreamShortcutEntity>)
}
