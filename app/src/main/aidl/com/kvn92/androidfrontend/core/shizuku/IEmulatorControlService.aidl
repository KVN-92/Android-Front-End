package com.kvn92.androidfrontend.core.shizuku;

interface IEmulatorControlService {
    void destroy() = 16777114;

    String ping() = 1;
    boolean forceStopPackage(String packageName) = 2;
    boolean isPackageRunning(String packageName) = 3;
    boolean setGameModePerformance(String packageName) = 4;
    boolean startActivityOnDisplay(
        String packageName,
        String activityName,
        String action,
        String dataUri,
        String mimeType,
        in String[] extraKeys,
        in String[] extraValues,
        int displayId
    ) = 5;
    int autoGrantSelfPermissions(String launcherPackage) = 6;
    boolean installStagedApk(String apkPath) = 7;
    boolean setWifiEnabled(boolean enabled) = 8;
}
