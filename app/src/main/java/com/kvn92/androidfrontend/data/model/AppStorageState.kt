package com.kvn92.androidfrontend.data.model

/**
 * Pure immutable snapshot of the default user-accessible `/ConsoleFrontEnd` app folder state.
 * Contains zero Android or `java.io.File` imports so `ui/` stays strictly decoupled.
 */
data class AppStorageState(
    val hasAllFilesAccess: Boolean = false,
    val isRootReady: Boolean = false,
    val displayRootPath: String = "/ConsoleFrontEnd",
    val appRootAbsolutePath: String = "",
    val defaultRomsDisplayPath: String = "/ConsoleFrontEnd/ROMs",
    val defaultGameArtDisplayPath: String = "/ConsoleFrontEnd/downloaded_media",
    val defaultMusicDisplayPath: String = "/ConsoleFrontEnd/music",
    val defaultBackupsDisplayPath: String = "/ConsoleFrontEnd/backups",
    val defaultLogsDisplayPath: String = "/ConsoleFrontEnd/logs",
    val hasRemovableSdCard: Boolean = false,
    val primarySdCardVolumeUuid: String? = null
)

enum class RomDownloadTarget(val label: String) {
    INTERNAL("Internal (/ConsoleFrontEnd/ROMs)"),
    SECONDARY_SD("SD Card")
}

object GameStorageSource {
    const val INTERNAL = "INTERNAL"
    const val SECONDARY = "SECONDARY"
    const val CLOUD = "CLOUD"
}

