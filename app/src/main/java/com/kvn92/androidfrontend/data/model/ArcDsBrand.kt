package com.kvn92.androidfrontend.data.model

/**
 * Centralized ArcDS brand metadata and file naming constants.
 */
object ArcDsBrand {
    const val APP_NAME: String = "ArcDS"
    const val TAGLINE: String = "Handheld OS"
    const val FILE_PREFIX: String = "arcds"
    const val LEGACY_APP_NAME: String = "Console Front-End"

    fun backupFileName(timestampToken: String): String =
        "${FILE_PREFIX}_backup_$timestampToken.json"

    fun diagnosticReportFileName(timestampToken: String): String =
        "${FILE_PREFIX}_diagnostics_$timestampToken.txt"
}
