package com.kvn92.arcds

import com.kvn92.arcds.core.system.StorageUriUtils
import com.kvn92.arcds.core.system.StorageUriUtils.StorageVolumeKind
import com.kvn92.arcds.data.local.LauncherPreferences
import com.kvn92.arcds.data.model.AppStorageState
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.RomDownloadTarget
import com.kvn92.arcds.data.remote.impl.GitHubUpdateSchedule
import com.kvn92.arcds.ui.components.GameLaunchErrorState
import com.kvn92.arcds.ui.components.LaunchErrorAction
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.viewmodel.SettingsCategory
import com.kvn92.arcds.viewmodel.SettingsRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherPolishAndHandoffTest {

    @Test
    fun storageVolumeClassificationSeparatesInternalAndRemovableSdCard() {
        // Internal SAF tree / document URIs
        assertEquals(
            StorageVolumeKind.INTERNAL,
            StorageUriUtils.classifyStorageVolume(
                "content://com.android.externalstorage.documents/tree/primary%3AROMs"
            )
        )
        assertEquals(
            StorageVolumeKind.INTERNAL,
            StorageUriUtils.classifyStorageVolume(
                "content://com.android.externalstorage.documents/tree/home%3AROMs"
            )
        )
        assertEquals(
            StorageVolumeKind.INTERNAL,
            StorageUriUtils.classifyStorageVolume("file:///storage/emulated/0/ArcDS/ROMs")
        )
        assertEquals(
            StorageVolumeKind.INTERNAL,
            StorageUriUtils.classifyStorageVolume("file:///storage/emulated/0/ConsoleFrontEnd/ROMs")
        )

        // Removable SD card SAF tree / file URIs
        assertEquals(
            StorageVolumeKind.REMOVABLE_SD,
            StorageUriUtils.classifyStorageVolume(
                "content://com.android.externalstorage.documents/tree/9016-4EF8%3AROMs"
            )
        )
        assertEquals(
            StorageVolumeKind.REMOVABLE_SD,
            StorageUriUtils.classifyStorageVolume("file:///storage/9016-4EF8/ROMs")
        )

        // Unrecognized URIs
        assertEquals(
            StorageVolumeKind.UNKNOWN,
            StorageUriUtils.classifyStorageVolume("https://example.com/roms")
        )
    }

    @Test
    fun safDocumentUriDecodesToPosixFilePathsForInternalAndSdCard() {
        val internalFile = StorageUriUtils.resolveDirectFileFromSafDocumentUri(
            "content://com.android.externalstorage.documents/tree/primary%3AROMs/document/primary%3AROMs%2Fsnes%2FChrono%20Trigger.sfc"
        )
        assertEquals("/storage/emulated/0/ROMs/snes/Chrono Trigger.sfc", internalFile?.path)

        val sdFile = StorageUriUtils.resolveDirectFileFromSafDocumentUri(
            "content://com.android.externalstorage.documents/tree/9016-4EF8%3AROMs/document/9016-4EF8%3AROMs%2Fpsx%2FFinal%20Fantasy%20VII.chd"
        )
        assertEquals("/storage/9016-4EF8/ROMs/psx/Final Fantasy VII.chd", sdFile?.path)

        assertNull(StorageUriUtils.resolveDirectFileFromSafDocumentUri("file:///storage/emulated/0/test.sfc"))
    }

    @Test
    fun initialDocumentUriTargetsRequestedVolume() {
        assertEquals(
            "content://com.android.externalstorage.documents/document/primary%3A",
            StorageUriUtils.buildInitialDocumentUriForVolume("primary")
        )
        assertEquals(
            "content://com.android.externalstorage.documents/document/9016-4EF8%3A",
            StorageUriUtils.buildInitialDocumentUriForVolume("9016-4EF8")
        )
    }

    @Test
    fun sdCardSettingsRowsAreHiddenWhenNoSdCardIsDetected() {
        val withoutSd = SettingsCategory.LIBRARY_MEDIA.visibleRows(hasRemovableSdCard = false)
        assertFalse(SettingsRow.SECONDARY_ROM_FOLDER in withoutSd)
        assertFalse(SettingsRow.ROM_DOWNLOAD_TARGET in withoutSd)
        assertTrue(SettingsRow.ROM_FOLDER in withoutSd)

        val withSd = SettingsCategory.LIBRARY_MEDIA.visibleRows(hasRemovableSdCard = true)
        assertTrue(SettingsRow.SECONDARY_ROM_FOLDER in withSd)
        assertTrue(SettingsRow.ROM_DOWNLOAD_TARGET in withSd)

        val storageNoSd = AppStorageState(hasRemovableSdCard = false)
        assertEquals("SD Card", RomDownloadTarget.SECONDARY_SD.label)
        assertFalse(storageNoSd.hasRemovableSdCard)
    }

    @Test
    fun autoCheckForUpdatesDefaultsEnabledAndThrottlesTo24Hours() {
        assertTrue(LauncherPreferences().autoCheckUpdatesEnabled)

        val now = 1_700_000_000_000L
        val twentyFourHours = 24L * 60L * 60L * 1000L

        assertFalse(
            GitHubUpdateSchedule.shouldAutoCheck(
                autoCheckEnabled = false,
                lastCheckEpochMs = 0L,
                nowEpochMs = now
            )
        )
        assertTrue(
            GitHubUpdateSchedule.shouldAutoCheck(
                autoCheckEnabled = true,
                lastCheckEpochMs = 0L,
                nowEpochMs = now
            )
        )
        assertFalse(
            GitHubUpdateSchedule.shouldAutoCheck(
                autoCheckEnabled = true,
                lastCheckEpochMs = now - (twentyFourHours - 60_000L),
                nowEpochMs = now
            )
        )
        assertTrue(
            GitHubUpdateSchedule.shouldAutoCheck(
                autoCheckEnabled = true,
                lastCheckEpochMs = now - twentyFourHours,
                nowEpochMs = now
            )
        )
    }

    @Test
    fun topPageVisorHubsAndAppDrawerHaveSixUniqueAccentColors() {
        val hubs = LauncherHub.entries
        assertEquals(5, hubs.size)
        val primaryColors = hubs.map { ConsolePlatformPalette.forHub(it).primaryAccent } +
            ConsolePlatformPalette.appDrawerStyle.primaryAccent
        assertEquals(
            "Every Top Page Visor hub and the dedicated App Drawer must have its own distinct accent color",
            6,
            primaryColors.toSet().size
        )
    }

    @Test
    fun gameLaunchErrorStateExposesOpenEmulatorActionOnlyWhenInstalledPackageAvailable() {
        val sampleGame = GameItem(
            id = "g1",
            consoleId = "snes",
            title = "Chrono Trigger"
        )
        val handoffError = GameLaunchErrorState(
            game = sampleGame,
            emulatorName = "RetroArch 64-bit",
            packageName = "com.retroarch.aarch64",
            headline = "Could not launch Chrono Trigger",
            reason = "Android blocked direct ROM handoff.",
            canOpenAppDirectly = true
        )
        assertEquals(
            listOf(
                LaunchErrorAction.RETRY,
                LaunchErrorAction.OPEN_APP_DIRECTLY,
                LaunchErrorAction.CHANGE_EMULATOR,
                LaunchErrorAction.DISMISS
            ),
            handoffError.availableActions
        )

        val missingEmulatorError = handoffError.copy(
            canOpenAppDirectly = false
        )
        assertEquals(
            listOf(
                LaunchErrorAction.RETRY,
                LaunchErrorAction.CHANGE_EMULATOR,
                LaunchErrorAction.DISMISS
            ),
            missingEmulatorError.availableActions
        )
    }
}
