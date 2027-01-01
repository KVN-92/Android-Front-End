package com.kvn92.arcds.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.kvn92.arcds.data.local.dao.CollectionDao
import com.kvn92.arcds.data.local.dao.ConsoleDao
import com.kvn92.arcds.data.local.dao.DownloadQueueDao
import com.kvn92.arcds.data.local.dao.EmulatorProfileDao
import com.kvn92.arcds.data.local.dao.GameDao
import com.kvn92.arcds.data.local.dao.RaCacheDao
import com.kvn92.arcds.data.local.dao.ShortcutDao
import com.kvn92.arcds.data.local.entity.AppShortcutEntity
import com.kvn92.arcds.data.local.entity.CollectionEntity
import com.kvn92.arcds.data.local.entity.CollectionItemEntity
import com.kvn92.arcds.data.local.entity.ConsoleEntity
import com.kvn92.arcds.data.local.entity.DownloadQueueEntity
import com.kvn92.arcds.data.local.entity.EmulatorProfileEntity
import com.kvn92.arcds.data.local.entity.GameEntity
import com.kvn92.arcds.data.local.entity.RaCacheEntity

@Database(
    entities = [
        ConsoleEntity::class,
        GameEntity::class,
        EmulatorProfileEntity::class,
        AppShortcutEntity::class,
        CollectionEntity::class,
        CollectionItemEntity::class,
        DownloadQueueEntity::class,
        RaCacheEntity::class
    ],
    version = 13,
    exportSchema = false
)
abstract class LauncherDatabase : RoomDatabase() {
    abstract fun consoleDao(): ConsoleDao
    abstract fun gameDao(): GameDao
    abstract fun emulatorProfileDao(): EmulatorProfileDao
    abstract fun shortcutDao(): ShortcutDao
    abstract fun collectionDao(): CollectionDao
    abstract fun downloadQueueDao(): DownloadQueueDao
    abstract fun raCacheDao(): RaCacheDao

    companion object {
        const val DATABASE_NAME = "arcds.db"
        const val LEGACY_DATABASE_NAME = "console_frontend.db"
        private val migrationLock = Any()
        @Volatile
        private var lastCheckedTargetPath: String? = null

        fun migrateLegacyDatabaseIfNeeded(context: Context): Boolean {
            val appContext = context.applicationContext
            val targetDb = appContext.getDatabasePath(DATABASE_NAME)
            val targetPath = targetDb.path
            if (lastCheckedTargetPath == targetPath) return false
            return synchronized(migrationLock) {
                if (lastCheckedTargetPath == targetPath) return@synchronized false
                val legacyDb = appContext.getDatabasePath(LEGACY_DATABASE_NAME)
                lastCheckedTargetPath = targetPath
                if (targetDb.exists() || !legacyDb.exists()) return@synchronized false

                targetDb.parentFile?.mkdirs()
                val movedMain = moveOrCopyFile(legacyDb, targetDb)
                if (!movedMain) return@synchronized false

                for (suffix in listOf("-wal", "-shm", "-journal")) {
                    val legacySidecar = java.io.File("${legacyDb.path}$suffix")
                    val targetSidecar = java.io.File("${targetDb.path}$suffix")
                    if (legacySidecar.exists() && !targetSidecar.exists()) {
                        moveOrCopyFile(legacySidecar, targetSidecar)
                    }
                }
                true
            }
        }

        private fun moveOrCopyFile(src: java.io.File, dst: java.io.File): Boolean =
            runCatching {
                if (src.renameTo(dst)) return@runCatching true
                src.copyTo(dst, overwrite = false)
                src.delete()
                true
            }.getOrDefault(false)

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN customTitle TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE games ADD COLUMN overrideEmulatorProfileId TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN overrideRetroArchCore TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN discUrisJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE games ADD COLUMN raGameIdOverride TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN guideUriOverride TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN guideBookmarkPage INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE games ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE emulator_profiles ADD COLUMN isCustom INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_shortcuts ADD COLUMN playTimeMinutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS collections (" +
                        "id TEXT NOT NULL PRIMARY KEY, " +
                        "name TEXT NOT NULL, " +
                        "isPinnedToHome INTEGER NOT NULL DEFAULT 0, " +
                        "createdAtEpochMs INTEGER NOT NULL DEFAULT 0)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS collection_items (" +
                        "collectionId TEXT NOT NULL, " +
                        "itemKey TEXT NOT NULL, " +
                        "addedAtEpochMs INTEGER NOT NULL DEFAULT 0, " +
                        "PRIMARY KEY(collectionId, itemKey))"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN clearLogoUrl TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN screenshotUrl TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN videoUriOverride TEXT")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN storageSource TEXT NOT NULL DEFAULT 'INTERNAL'")
                db.execSQL("ALTER TABLE games ADD COLUMN isStorageOffline INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN romMd5Hash TEXT")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS download_queue (" +
                        "id TEXT NOT NULL PRIMARY KEY, " +
                        "gameId TEXT NOT NULL, " +
                        "rommRomId TEXT NOT NULL, " +
                        "consoleId TEXT NOT NULL, " +
                        "title TEXT NOT NULL, " +
                        "fileName TEXT NOT NULL, " +
                        "targetFolderUri TEXT NOT NULL, " +
                        "storageSource TEXT NOT NULL, " +
                        "partFilePath TEXT, " +
                        "downloadedUri TEXT, " +
                        "status TEXT NOT NULL, " +
                        "bytesDownloaded INTEGER NOT NULL DEFAULT 0, " +
                        "totalBytes INTEGER NOT NULL DEFAULT -1, " +
                        "errorMessage TEXT, " +
                        "createdAtEpochMs INTEGER NOT NULL DEFAULT 0, " +
                        "updatedAtEpochMs INTEGER NOT NULL DEFAULT 0)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS ra_cache (" +
                        "cacheKey TEXT NOT NULL PRIMARY KEY, " +
                        "payloadJson TEXT NOT NULL, " +
                        "updatedAtEpochMs INTEGER NOT NULL DEFAULT 0)"
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_shortcuts ADD COLUMN preferredLaunchScreen TEXT")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN developer TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN publisher TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN genre TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN players TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN rating REAL")
                db.execSQL("ALTER TABLE games ADD COLUMN playStatus TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("DROP TABLE IF EXISTS stream_shortcuts")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_shortcuts ADD COLUMN customCategory TEXT")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE emulator_profiles ADD COLUMN preferredLaunchScreen TEXT")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_games_consoleId_isHidden ON games (consoleId, isHidden)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_games_isFavorite ON games (isFavorite)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_games_lastPlayedEpochMs ON games (lastPlayedEpochMs)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_emulator_profiles_consoleId ON emulator_profiles (consoleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_download_queue_status ON download_queue (status)")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN videoPreviewUrl TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN metacriticScore INTEGER")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN box3dArtUrl TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN spineArtUrl TEXT")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN boxBackArtUrl TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN boxFullArtUrl TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN cartDiscArtUrl TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN titleScreenUrl TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN bannerArtUrl TEXT")
                db.execSQL("ALTER TABLE games ADD COLUMN launchboxDbId INTEGER")
            }
        }

        fun create(context: Context): LauncherDatabase {
            val appContext = context.applicationContext
            migrateLegacyDatabaseIfNeeded(appContext)
            return Room.databaseBuilder(
                appContext,
                LauncherDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    MIGRATION_9_10,
                    MIGRATION_10_11,
                    MIGRATION_11_12,
                    MIGRATION_12_13
                )
                .build()
        }
    }
}
