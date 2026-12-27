package com.kvn92.androidfrontend.core.system

/**
 * Live Android device vitals and permission readiness snapshot for top bars,
 * Companion desk, and Quick Android Panel.
 */
data class SystemStatusSnapshot(
    val clockText: String = "--:--",
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val isWifiEnabled: Boolean = false,
    val isWifiConnected: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val hasBluetoothPermission: Boolean = true,
    val mediaVolumeFraction: Float = 0.5f,
    val mediaVolumeStep: Int = 0,
    val mediaVolumeMax: Int = 15,
    val isMediaMuted: Boolean = false,
    val brightnessFraction: Float = 0.5f,
    val isAutoBrightnessEnabled: Boolean = false,
    val canWriteSystemSettings: Boolean = false,
    val isDefaultHomeLauncher: Boolean = false,
    val canRequestInstallPackages: Boolean = false,
    val isIgnoringBatteryOptimizations: Boolean = false,
    val hasNotificationsPermission: Boolean = true
)
