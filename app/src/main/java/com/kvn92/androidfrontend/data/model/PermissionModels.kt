package com.kvn92.androidfrontend.data.model

/**
 * Identifiers for the 8 user-managed Android permissions and readiness toggles.
 * Pure Kotlin (zero Android imports) so resolution logic is unit-testable on JVM.
 */
enum class LauncherPermissionId {
    ALL_FILES_ACCESS,
    DEFAULT_HOME,
    BLUETOOTH_CONNECT,
    SYSTEM_BRIGHTNESS,
    INSTALL_UNKNOWN_APPS,
    UNRESTRICTED_BATTERY,
    POST_NOTIFICATIONS,
    OVERLAY_FALLBACK
}

enum class PermissionTier(val label: String) {
    ESSENTIAL("ESSENTIAL"),
    ENHANCED("ENHANCED EXPERIENCE")
}

data class LauncherPermissionItem(
    val id: LauncherPermissionId,
    val tier: PermissionTier,
    val title: String,
    val reason: String,
    val flipHint: String,
    val granted: Boolean,
    val usesInAppPopup: Boolean
)

data class PermissionsReadinessSnapshot(
    val items: List<LauncherPermissionItem>
) {
    val grantedCount: Int get() = items.count { it.granted }
    val totalCount: Int get() = items.size
    val essentialGrantedCount: Int get() = items.count { it.tier == PermissionTier.ESSENTIAL && it.granted }
    val essentialTotalCount: Int get() = items.count { it.tier == PermissionTier.ESSENTIAL }
    val allEssentialGranted: Boolean get() = items.none { it.tier == PermissionTier.ESSENTIAL && !it.granted }
    val allGranted: Boolean get() = items.isNotEmpty() && items.all { it.granted }
}

object PermissionsReadinessResolver {
    fun resolve(
        sdkInt: Int,
        hasAllFilesAccess: Boolean,
        isDefaultHome: Boolean,
        hasBluetoothPermission: Boolean,
        canWriteSystemSettings: Boolean,
        canRequestInstallPackages: Boolean,
        isIgnoringBatteryOptimizations: Boolean,
        hasNotificationsPermission: Boolean,
        canDrawOverlays: Boolean,
        showDualScreenOverlayOption: Boolean,
        isDualScreen: Boolean = showDualScreenOverlayOption
    ): PermissionsReadinessSnapshot {
        val items = buildList {
            add(
                LauncherPermissionItem(
                    id = LauncherPermissionId.ALL_FILES_ACCESS,
                    tier = PermissionTier.ESSENTIAL,
                    title = "All Files Access",
                    reason = "Creates /ConsoleFrontEnd/ folders automatically and scans ROMs quietly.",
                    flipHint = if (sdkInt >= 30) {
                        "Opens Android Settings → flip 'Allow access to manage all files', then press Back."
                    } else {
                        "Choose 'Allow' on the storage popup."
                    },
                    granted = hasAllFilesAccess,
                    usesInAppPopup = sdkInt < 30
                )
            )
            add(
                LauncherPermissionItem(
                    id = LauncherPermissionId.DEFAULT_HOME,
                    tier = PermissionTier.ESSENTIAL,
                    title = "Default Home App",
                    reason = if (isDualScreen) {
                        "Makes the Home button always return to the launcher and restore the bottom screen."
                    } else {
                        "Makes the Home button always return directly to Console Front-End."
                    },
                    flipHint = "Select Console Front-End and choose 'Always' so Home brings you back here.",
                    granted = isDefaultHome,
                    usesInAppPopup = true
                )
            )
            if (sdkInt >= 31) {
                add(
                    LauncherPermissionItem(
                        id = LauncherPermissionId.BLUETOOTH_CONNECT,
                        tier = PermissionTier.ENHANCED,
                        title = "Nearby Devices / Bluetooth",
                        reason = "Lets Quick Settings show live Bluetooth On/Off status on Android 12+.",
                        flipHint = "Choose 'Allow' on the Nearby Devices popup so Quick Settings shows live Bluetooth status.",
                        granted = hasBluetoothPermission,
                        usesInAppPopup = true
                    )
                )
            }
            add(
                LauncherPermissionItem(
                    id = LauncherPermissionId.SYSTEM_BRIGHTNESS,
                    tier = PermissionTier.ENHANCED,
                    title = "Modify System Settings",
                    reason = "Lets Brightness sliders control full device brightness instead of only this window.",
                    flipHint = "Opens Android Settings → flip 'Allow modifying system settings', then press Back.",
                    granted = canWriteSystemSettings,
                    usesInAppPopup = false
                )
            )
            add(
                LauncherPermissionItem(
                    id = LauncherPermissionId.INSTALL_UNKNOWN_APPS,
                    tier = PermissionTier.ENHANCED,
                    title = "Install Unknown Apps",
                    reason = "Lets built-in GitHub updates install cleanly without bouncing you mid-update.",
                    flipHint = "Opens Android Settings → flip 'Allow from this source', then press Back.",
                    granted = canRequestInstallPackages,
                    usesInAppPopup = false
                )
            )
            add(
                LauncherPermissionItem(
                    id = LauncherPermissionId.UNRESTRICTED_BATTERY,
                    tier = PermissionTier.ENHANCED,
                    title = "Unrestricted Battery",
                    reason = if (isDualScreen) {
                        "Keeps long RomM downloads and the bottom Companion screen alive while gaming."
                    } else {
                        "Keeps long RomM downloads and background artwork scrapes alive while gaming."
                    },
                    flipHint = if (isDualScreen) {
                        "Choose 'Allow' to stop Android from pausing downloads or the bottom screen while gaming."
                    } else {
                        "Choose 'Allow' to stop Android from pausing background downloads while gaming."
                    },
                    granted = isIgnoringBatteryOptimizations,
                    usesInAppPopup = true
                )
            )
            if (sdkInt >= 33) {
                add(
                    LauncherPermissionItem(
                        id = LauncherPermissionId.POST_NOTIFICATIONS,
                        tier = PermissionTier.ENHANCED,
                        title = "Notifications",
                        reason = "Shows quiet progress bars with Pause and Cancel buttons during downloads and scrapes.",
                        flipHint = "Choose 'Allow' to show quiet progress bars with Pause/Cancel during downloads.",
                        granted = hasNotificationsPermission,
                        usesInAppPopup = true
                    )
                )
            }
            if (showDualScreenOverlayOption) {
                add(
                    LauncherPermissionItem(
                        id = LauncherPermissionId.OVERLAY_FALLBACK,
                        tier = PermissionTier.ENHANCED,
                        title = "Display Over Other Apps",
                        reason = "Backup window fallback if a dual-screen device blocks the bottom Companion screen.",
                        flipHint = "Opens Android Settings → flip 'Allow display over other apps', then press Back.",
                        granted = canDrawOverlays,
                        usesInAppPopup = false
                    )
                )
            }
        }
        return PermissionsReadinessSnapshot(items = items)
    }
}
