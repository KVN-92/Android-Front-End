package com.kvn92.androidfrontend.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.EmulatorProfileDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.dao.ShortcutDao
import com.kvn92.androidfrontend.data.local.entity.AppShortcutEntity
import com.kvn92.androidfrontend.data.local.entity.ConsoleEntity
import com.kvn92.androidfrontend.data.local.entity.EmulatorProfileEntity
import com.kvn92.androidfrontend.data.local.entity.GameEntity
import com.kvn92.androidfrontend.data.local.entity.StreamShortcutEntity

@Database(
    entities = [
        ConsoleEntity::class,
        GameEntity::class,
        EmulatorProfileEntity::class,
        AppShortcutEntity::class,
        StreamShortcutEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LauncherDatabase : RoomDatabase() {
    abstract fun consoleDao(): ConsoleDao
    abstract fun gameDao(): GameDao
    abstract fun emulatorProfileDao(): EmulatorProfileDao
    abstract fun shortcutDao(): ShortcutDao

    companion object {
        private const val DATABASE_NAME = "console_frontend.db"

        fun create(context: Context): LauncherDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                LauncherDatabase::class.java,
                DATABASE_NAME
            ).build()
    }
}
