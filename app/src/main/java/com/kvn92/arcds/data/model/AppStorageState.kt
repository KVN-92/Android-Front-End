package com.kvn92.arcds.data.model

/**
 * Pure immutable snapshot of the default user-accessible `/ArcDS` app folder state.
 * Contains zero Android or `java.io.File` imports so `ui/` stays strictly decoupled.
 */
data class AppStorageState(
    val hasAllFilesAccess: Boolean = false,
    val isRootReady: Boolean = false,
    val displayRootPath: String = "/ArcDS",
    val appRootAbsolutePath: String = "",
    val defaultRomsDisplayPath: String = "/ArcDS/ROMs",
    val defaultGameArtDisplayPath: String = "/ArcDS/downloaded_media",
    val defaultMusicDisplayPath: String = "/ArcDS/music",
    val defaultBackupsDisplayPath: String = "/ArcDS/backups",
    val defaultLogsDisplayPath: String = "/ArcDS/logs",
    val hasRemovableSdCard: Boolean = false,
    val primarySdCardVolumeUuid: String? = null
)

enum class RomDownloadTarget(val label: String) {
    INTERNAL("Internal (/ArcDS/ROMs)"),
    SECONDARY_SD("SD Card")
}

object GameStorageSource {
    const val INTERNAL = "INTERNAL"
    const val SECONDARY = "SECONDARY"
    const val CLOUD = "CLOUD"
}

