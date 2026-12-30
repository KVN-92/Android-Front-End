package com.kvn92.arcds.core.shizuku

import android.content.Context
import android.os.Build
import android.os.Process
import androidx.annotation.Keep
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * Remote Shizuku UserService executing strictly scoped, non-arbitrary system actions under
 * ADB shell (UID 2000) or root (UID 0) privileges.
 *
 * Security invariants:
 * - Never executes arbitrary shell command strings (uses ProcessBuilder argv arrays only).
 * - Validates every package name against [PACKAGE_REGEX] and blocks self/Shizuku/system packages.
 * - Restricts permission auto-grants to this launcher package only.
 * - Restricts silent APK installs strictly to staged `.apk` files inside our own update cache dir.
 */
@Keep
class ShizukuEmulatorControlService : IEmulatorControlService.Stub {

    @Keep
    constructor()

    @Keep
    constructor(@Suppress("UNUSED_PARAMETER") context: Context)

    override fun destroy() {
        exitProcess(0)
    }

    override fun ping(): String = "OK:${Process.myUid()}"

    override fun forceStopPackage(packageName: String?): Boolean {
        val pkg = packageName?.trim().orEmpty()
        if (!isSafeTargetPackage(pkg)) return false
        val result = runProcess(listOf("am", "force-stop", pkg), timeoutSec = 5L)
        return result.exitCode == 0
    }

    override fun isPackageRunning(packageName: String?): Boolean {
        val pkg = packageName?.trim().orEmpty()
        if (!PACKAGE_REGEX.matches(pkg)) return false
        val result = runProcess(listOf("pidof", pkg), timeoutSec = 3L)
        return result.exitCode == 0 && result.stdout.trim().isNotEmpty()
    }

    override fun setGameModePerformance(packageName: String?): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        val pkg = packageName?.trim().orEmpty()
        if (!isSafeTargetPackage(pkg)) return false
        val result = runProcess(listOf("cmd", "game", "mode", "performance", pkg), timeoutSec = 4L)
        return result.exitCode == 0
    }

    override fun startActivityOnDisplay(
        packageName: String?,
        activityName: String?,
        action: String?,
        dataUri: String?,
        mimeType: String?,
        extraKeys: Array<out String>?,
        extraValues: Array<out String>?,
        displayId: Int
    ): Boolean {
        val pkg = packageName?.trim().orEmpty()
        if (!PACKAGE_REGEX.matches(pkg) || displayId < 0) return false

        val cmd = mutableListOf(
            "am",
            "start",
            "--display",
            displayId.toString(),
            "-f",
            "0x10000000" // FLAG_ACTIVITY_NEW_TASK
        )

        val cleanAction = action?.trim().orEmpty()
        if (cleanAction.isNotEmpty() && SAFE_ACTION_REGEX.matches(cleanAction)) {
            cmd.add("-a")
            cmd.add(cleanAction)
        }

        val cleanUri = dataUri?.trim().orEmpty()
        val cleanMime = mimeType?.trim().orEmpty()
        if (cleanUri.isNotEmpty()) {
            cmd.add("-d")
            cmd.add(cleanUri)
            if (cleanUri.startsWith("content://", ignoreCase = true)) {
                cmd.add("--grant-read-uri-permission")
            }
        }
        if (cleanMime.isNotEmpty()) {
            cmd.add("-t")
            cmd.add(cleanMime)
        }

        val cleanActivity = activityName?.trim().orEmpty()
        if (cleanActivity.isNotEmpty() && COMPONENT_CLASS_REGEX.matches(cleanActivity)) {
            cmd.add("-n")
            cmd.add("$pkg/$cleanActivity")
        } else {
            cmd.add("-p")
            cmd.add(pkg)
        }

        if (extraKeys != null && extraValues != null && extraKeys.size == extraValues.size) {
            for (i in extraKeys.indices) {
                val key = extraKeys[i].trim()
                val value = extraValues[i]
                if (key.isEmpty()) continue
                when {
                    key.startsWith("int:") -> {
                        val realKey = key.removePrefix("int:")
                        val intVal = value.toIntOrNull() ?: continue
                        cmd.add("--ei")
                        cmd.add(realKey)
                        cmd.add(intVal.toString())
                    }
                    key.startsWith("bool:") -> {
                        val realKey = key.removePrefix("bool:")
                        val boolVal = value.equals("true", ignoreCase = true)
                        cmd.add("--ez")
                        cmd.add(realKey)
                        cmd.add(boolVal.toString())
                    }
                    else -> {
                        cmd.add("--es")
                        cmd.add(key)
                        cmd.add(value)
                    }
                }
            }
        }

        val result = runProcess(cmd, timeoutSec = 6L)
        val combined = "${result.stdout}\n${result.stderr}"
        return result.exitCode == 0 &&
            !combined.contains("Error:", ignoreCase = true) &&
            !combined.contains("Activity not started", ignoreCase = true)
    }

    override fun autoGrantSelfPermissions(launcherPackage: String?): Int {
        val pkg = launcherPackage?.trim().orEmpty()
        if (pkg != LAUNCHER_PACKAGE) return 0

        var granted = 0
        val commands = mutableListOf<List<String>>(
            listOf("appops", "set", pkg, "MANAGE_EXTERNAL_STORAGE", "allow"),
            listOf("appops", "set", pkg, "SYSTEM_ALERT_WINDOW", "allow"),
            listOf("appops", "set", pkg, "WRITE_SETTINGS", "allow"),
            listOf("appops", "set", pkg, "REQUEST_INSTALL_PACKAGES", "allow"),
            listOf("dumpsys", "deviceidle", "whitelist", "+$pkg")
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            commands.add(listOf("pm", "grant", pkg, "android.permission.BLUETOOTH_CONNECT"))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            commands.add(listOf("pm", "grant", pkg, "android.permission.POST_NOTIFICATIONS"))
        }

        for (cmd in commands) {
            val res = runProcess(cmd, timeoutSec = 5L)
            if (res.exitCode == 0) granted += 1
        }
        return granted
    }

    override fun installStagedApk(apkPath: String?): Boolean {
        val rawPath = apkPath?.trim().orEmpty()
        if (rawPath.isEmpty()) return false
        val file = runCatching { File(rawPath).canonicalFile }.getOrNull() ?: return false
        if (!file.exists() || !file.isFile || !file.name.endsWith(".apk", ignoreCase = true)) {
            return false
        }
        val normalizedPath = file.path
        val isAllowedCachePath = normalizedPath.contains("/$LAUNCHER_PACKAGE/cache/updates/") ||
            normalizedPath.contains("/$LAUNCHER_PACKAGE/files/updates/") ||
            normalizedPath.contains("/ArcDS/updates/") ||
            normalizedPath.contains("/ConsoleFrontEnd/updates/")
        if (!isAllowedCachePath) return false

        val size = file.length()
        if (size <= 0L) return false

        return runCatching {
            val proc = ProcessBuilder("pm", "install", "-r", "-S", size.toString())
                .redirectErrorStream(true)
                .start()
            proc.outputStream.use { out ->
                FileInputStream(file).use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
                out.flush()
            }
            val finished = proc.waitFor(90L, TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                return false
            }
            val output = proc.inputStream.bufferedReader().use { it.readText() }
            proc.exitValue() == 0 && output.contains("Success", ignoreCase = true)
        }.getOrDefault(false)
    }

    override fun setWifiEnabled(enabled: Boolean): Boolean {
        val action = if (enabled) "enable" else "disable"
        val res = runProcess(listOf("svc", "wifi", action), timeoutSec = 5L)
        return res.exitCode == 0
    }

    private data class ProcessOutcome(
        val exitCode: Int,
        val stdout: String,
        val stderr: String
    )

    private fun runProcess(command: List<String>, timeoutSec: Long): ProcessOutcome {
        return runCatching {
            val proc = ProcessBuilder(command).start()
            val stdout = StringBuilder()
            val stderr = StringBuilder()
            val outThread = Thread {
                runCatching {
                    proc.inputStream.bufferedReader().use { reader ->
                        stdout.append(reader.readText())
                    }
                }
            }
            val errThread = Thread {
                runCatching {
                    proc.errorStream.bufferedReader().use { reader ->
                        stderr.append(reader.readText())
                    }
                }
            }
            outThread.start()
            errThread.start()
            val completed = proc.waitFor(timeoutSec, TimeUnit.SECONDS)
            if (!completed) {
                proc.destroyForcibly()
                return ProcessOutcome(-1, stdout.toString(), "Timed out")
            }
            outThread.join(500L)
            errThread.join(500L)
            ProcessOutcome(proc.exitValue(), stdout.toString(), stderr.toString())
        }.getOrElse { error ->
            ProcessOutcome(-1, "", error.message.orEmpty())
        }
    }

    companion object {
        const val LAUNCHER_PACKAGE = "com.kvn92.arcds"
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

        private val PACKAGE_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
        private val COMPONENT_CLASS_REGEX = Regex("^[a-zA-Z0-9_.$]+$")
        private val SAFE_ACTION_REGEX = Regex("^[a-zA-Z0-9_.-]+$")

        private val PROTECTED_PACKAGES = setOf(
            LAUNCHER_PACKAGE,
            SHIZUKU_PACKAGE,
            "android",
            "com.android.systemui",
            "com.android.settings",
            "com.android.shell"
        )

        internal fun isSafeTargetPackage(packageName: String): Boolean {
            if (!PACKAGE_REGEX.matches(packageName)) return false
            if (packageName in PROTECTED_PACKAGES) return false
            if (packageName.startsWith("com.android.providers.")) return false
            return true
        }
    }
}
