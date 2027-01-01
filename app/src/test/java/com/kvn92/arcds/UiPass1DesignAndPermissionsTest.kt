package com.kvn92.arcds

import androidx.compose.ui.graphics.Color
import com.kvn92.arcds.core.system.BackupPreferencesSnapshot
import com.kvn92.arcds.core.system.LauncherBackupCodec
import com.kvn92.arcds.core.system.LauncherBackupPayload
import com.kvn92.arcds.core.system.StorageUriUtils
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.LauncherPermissionId
import com.kvn92.arcds.data.model.PermissionTier
import com.kvn92.arcds.data.model.PermissionsReadinessResolver
import com.kvn92.arcds.data.model.UiSoundPack
import com.kvn92.arcds.ui.audio.ConsoleWaveforms
import com.kvn92.arcds.ui.theme.ConsoleThemeCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class UiPass1DesignAndPermissionsTest {

    @Test
    fun `permissions resolver handles api 29 single screen`() {
        val snapshot = PermissionsReadinessResolver.resolve(
            sdkInt = 29,
            hasAllFilesAccess = true,
            isDefaultHome = false,
            hasBluetoothPermission = false,
            canWriteSystemSettings = false,
            canRequestInstallPackages = true,
            isIgnoringBatteryOptimizations = false,
            hasNotificationsPermission = false,
            canDrawOverlays = false,
            showDualScreenOverlayOption = false
        )

        val ids = snapshot.items.map { it.id }
        assertEquals(
            listOf(
                LauncherPermissionId.ALL_FILES_ACCESS,
                LauncherPermissionId.DEFAULT_HOME,
                LauncherPermissionId.SYSTEM_BRIGHTNESS,
                LauncherPermissionId.INSTALL_UNKNOWN_APPS,
                LauncherPermissionId.UNRESTRICTED_BATTERY
            ),
            ids
        )
        assertTrue(snapshot.items.first { it.id == LauncherPermissionId.ALL_FILES_ACCESS }.usesInAppPopup)
        assertEquals(5, snapshot.totalCount)
        assertEquals(2, snapshot.grantedCount)
        assertEquals(1, snapshot.essentialGrantedCount)
        assertEquals(2, snapshot.essentialTotalCount)
        assertFalse(snapshot.allEssentialGranted)
        assertFalse(snapshot.allGranted)
    }

    @Test
    fun `permissions resolver handles api 31 single screen`() {
        val snapshot = PermissionsReadinessResolver.resolve(
            sdkInt = 31,
            hasAllFilesAccess = true,
            isDefaultHome = true,
            hasBluetoothPermission = true,
            canWriteSystemSettings = false,
            canRequestInstallPackages = false,
            isIgnoringBatteryOptimizations = false,
            hasNotificationsPermission = false,
            canDrawOverlays = false,
            showDualScreenOverlayOption = false
        )

        val ids = snapshot.items.map { it.id }
        assertEquals(6, ids.size)
        assertTrue(LauncherPermissionId.BLUETOOTH_CONNECT in ids)
        assertFalse(LauncherPermissionId.POST_NOTIFICATIONS in ids)
        assertFalse(LauncherPermissionId.OVERLAY_FALLBACK in ids)
        assertFalse(snapshot.items.first { it.id == LauncherPermissionId.ALL_FILES_ACCESS }.usesInAppPopup)
        assertEquals(3, snapshot.grantedCount)
        assertTrue(snapshot.allEssentialGranted)
        assertFalse(snapshot.allGranted)
    }

    @Test
    fun `permissions resolver handles api 33 dual screen with partial and full grants`() {
        val partial = PermissionsReadinessResolver.resolve(
            sdkInt = 33,
            hasAllFilesAccess = true,
            isDefaultHome = true,
            hasBluetoothPermission = false,
            canWriteSystemSettings = true,
            canRequestInstallPackages = false,
            isIgnoringBatteryOptimizations = true,
            hasNotificationsPermission = false,
            canDrawOverlays = false,
            showDualScreenOverlayOption = true
        )

        assertEquals(8, partial.totalCount)
        assertEquals(2, partial.items.count { it.tier == PermissionTier.ESSENTIAL })
        assertEquals(6, partial.items.count { it.tier == PermissionTier.ENHANCED })
        assertEquals(4, partial.grantedCount)
        assertEquals(2, partial.essentialGrantedCount)
        assertEquals(2, partial.essentialTotalCount)
        assertTrue(partial.allEssentialGranted)
        assertFalse(partial.allGranted)

        val full = PermissionsReadinessResolver.resolve(
            sdkInt = 33,
            hasAllFilesAccess = true,
            isDefaultHome = true,
            hasBluetoothPermission = true,
            canWriteSystemSettings = true,
            canRequestInstallPackages = true,
            isIgnoringBatteryOptimizations = true,
            hasNotificationsPermission = true,
            canDrawOverlays = true,
            showDualScreenOverlayOption = true
        )
        assertEquals(8, full.grantedCount)
        assertEquals(8, full.totalCount)
        assertTrue(full.allEssentialGranted)
        assertTrue(full.allGranted)
    }

    @Test
    fun `theme catalog exposes non-transparent surface tokens and pure black oled`() {
        ConsoleThemePack.entries.forEach { pack ->
            val tokens = ConsoleThemeCatalog.forPack(pack)
            assertTrue("${pack.name} glassSurface alpha", tokens.glassSurface.alpha > 0f)
            assertTrue("${pack.name} glassSurfaceStrong alpha", tokens.glassSurfaceStrong.alpha > 0f)
            assertTrue("${pack.name} glassBorder alpha", tokens.glassBorder.alpha > 0f)
            assertTrue("${pack.name} glassRimLight alpha", tokens.glassRimLight.alpha > 0f)
            assertTrue("${pack.name} scrim alpha", tokens.scrim.alpha > 0f)
        }

        val oled = ConsoleThemeCatalog.forPack(ConsoleThemePack.OLED)
        assertEquals(Color.Black, oled.background)
        assertEquals(Color.Black, oled.glassSurfaceStrong)
        assertFalse(oled.showSilkWaves)
        assertFalse(oled.showBokehMotes)
        assertFalse(oled.showScanlines)
        val light = ConsoleThemeCatalog.forPack(ConsoleThemePack.LIGHT)
        assertTrue(light.isLight)
        assertTrue(light.textPrimary != Color.White)
    }

    @Test
    fun `launch ignition chord waveforms are bounded audible distinct and muted-empty`() {
        val obsidian = ConsoleWaveforms.generateLaunchIgnitionChord(UiSoundPack.OBSIDIAN_TACTILE)
        val glass = ConsoleWaveforms.generateLaunchIgnitionChord(UiSoundPack.GLASS_CHIME)
        val retro = ConsoleWaveforms.generateLaunchIgnitionChord(UiSoundPack.RETRO_CLICK)
        val muted = ConsoleWaveforms.generateLaunchIgnitionChord(UiSoundPack.MUTED)

        assertTrue(muted.isEmpty())

        mapOf(
            "obsidian" to obsidian,
            "glass" to glass,
            "retro" to retro
        ).forEach { (name, samples) ->
            assertTrue("$name should not be empty", samples.isNotEmpty())
            assertTrue("$name start near zero", abs(samples.first().toInt()) <= 2)
            assertTrue("$name end near zero", abs(samples.last().toInt()) <= 2)
            val peak = samples.maxOf { abs(it.toInt()) }
            assertTrue("$name should be audible (peak=$peak)", peak > 100)
            assertTrue("$name should not clip (peak=$peak)", peak < Short.MAX_VALUE)
        }

        assertFalse(obsidian.contentEquals(glass))
        assertFalse(obsidian.contentEquals(retro))
        assertFalse(glass.contentEquals(retro))
    }

    @Test
    fun `backup codec round-trips ui pass 1 flags defaults legacy json and omits permission flags`() {
        val payload = LauncherBackupPayload(
            schemaVersion = 2,
            exportedAtEpochMs = 1766520000000L,
            appVersionName = "0.1.0-alpha.15",
            preferences = BackupPreferencesSnapshot(
                screenMode = "AUTO",
                swapDisplays = false,
                showPreviewPlaceholders = false,
                hapticsEnabled = true,
                includePrereleases = true,
                rommBaseUrl = "",
                raUsername = "",
                reduceMotion = true,
                showFloatingPrompts = false
            ),
            emulatorDefaults = emptyMap(),
            games = emptyList(),
            appShortcuts = emptyList()
        )

        val encoded = LauncherBackupCodec.encode(payload)
        assertFalse(encoded.contains("onboardingCompleted"))
        assertFalse(encoded.contains("permissionsSetupCompleted"))
        assertFalse(encoded.contains("bluetoothPermissionAsked"))
        assertFalse(encoded.contains("notificationsPermissionAsked"))

        val decoded = LauncherBackupCodec.decode(encoded).getOrThrow()
        assertTrue(decoded.preferences.reduceMotion)
        assertFalse(decoded.preferences.showFloatingPrompts)

        val legacyJson = """
            {
              "schemaVersion": 2,
              "exportedAtEpochMs": 1766520000000,
              "appVersionName": "0.1.0-alpha.15",
              "preferences": {
                "screenMode": "AUTO",
                "swapDisplays": false,
                "hapticsEnabled": true,
                "includePrereleases": true,
                "rommBaseUrl": "",
                "raUsername": ""
              },
              "emulatorDefaults": {},
              "games": []
            }
        """.trimIndent()
        val legacyDecoded = LauncherBackupCodec.decode(legacyJson).getOrThrow()
        assertFalse(legacyDecoded.preferences.reduceMotion)
        assertTrue(legacyDecoded.preferences.showFloatingPrompts)
    }

    @Test
    fun `friendly folder name strips content uri scheme and encoded colon`() {
        val uri = "content://com.android.externalstorage.documents/tree/primary%3AROMs%2FSNES"
        val friendly = StorageUriUtils.friendlyFolderName(uri)
        assertEquals("ROMs/SNES", friendly)
        assertFalse(friendly.contains("content://"))
        assertFalse(friendly.contains("%3A"))
    }
}
