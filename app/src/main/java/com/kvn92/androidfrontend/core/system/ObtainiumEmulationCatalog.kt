package com.kvn92.androidfrontend.core.system

import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.json.arr
import com.kvn92.androidfrontend.core.json.str
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder

/**
 * Dual one-tap optimization preset for Emulator Profiles.
 */
enum class EmulatorOptimizationMode(
    val label: String,
    val shortLabel: String,
    val subtitle: String
) {
    RETRO_ACHIEVEMENTS(
        label = "Achievement Hunter (RA)",
        shortLabel = "RA",
        subtitle = "Prefer RetroAchievements-compatible emulators & cores and warn before non-RA launches"
    ),
    PERFORMANCE(
        label = "Best Performance",
        shortLabel = "Perf",
        subtitle = "Prefer fastest emulators & cores for raw speed and silence RA launch warnings"
    );

    companion object {
        fun fromStored(raw: String?): EmulatorOptimizationMode =
            entries.firstOrNull { it.name == raw } ?: RETRO_ACHIEVEMENTS
    }
}

/**
 * Detected RetroArch installation on the user's device.
 */
data class DetectedRetroArchBuild(
    val packageName: String,
    val label: String
)

/**
 * Curated RetroAchievements, performance ranking, and Obtainium download metadata
 * overlaid onto any emulator or deduplicated RetroArch core profile.
 */
data class EmulatorCatalogMetadata(
    val supportsRetroAchievements: Boolean = false,
    val isRaBestForConsole: Boolean = false,
    val raNote: String? = null,
    val raRank: Int = 50,
    val performanceRank: Int = 50,
    val downloadUrl: String? = null,
    val obtainiumAppJson: String? = null,
    val isFromObtainiumRefresh: Boolean = false
)

/**
 * Parsed application entry from RJNY/Obtainium-Emulation-Pack JSON.
 */
data class ObtainiumPackEntry(
    val packageId: String,
    val name: String,
    val url: String,
    val categories: List<String> = emptyList(),
    val rawAppJson: String = ""
)

data class ObtainiumPackSyncResult(
    val entries: List<ObtainiumPackEntry>,
    val releaseTag: String,
    val rawSnapshotJson: String
)

/**
 * Pure-Kotlin parser, console mapper, and deep-link builder for
 * https://github.com/RJNY/Obtainium-Emulation-Pack (zero Android imports).
 */
object ObtainiumPackParser {

    const val OBTAINIUM_PACKAGE_PRIMARY = "dev.imranr.obtainium"
    const val OBTAINIUM_PACKAGE_FDROID = "dev.imranr.obtainium.fdroid"
    const val REPO_WEB_URL = "https://github.com/RJNY/Obtainium-Emulation-Pack"
    const val RETROARCH_DOWNLOAD_URL = "https://buildbot.libretro.com/stable/"

    fun isObtainiumInstalled(installedPackages: Set<String>): Boolean =
        OBTAINIUM_PACKAGE_PRIMARY in installedPackages ||
            OBTAINIUM_PACKAGE_FDROID in installedPackages

    /**
     * Parses Obtainium Emulation Pack JSON (either `{ "apps": [...] }` or top-level `[...]`).
     */
    @Suppress("UNCHECKED_CAST")
    fun parsePackJson(rawJson: String): List<ObtainiumPackEntry> {
        if (rawJson.isBlank()) return emptyList()
        val parsed = runCatching { SimpleJson.parse(rawJson) }.getOrNull() ?: return emptyList()
        val appObjects: List<Any?> = when (parsed) {
            is Map<*, *> -> (parsed as Map<String, Any?>).arr("apps").orEmpty()
            is List<*> -> parsed
            else -> emptyList()
        }

        val seen = LinkedHashSet<String>()
        return appObjects.mapNotNull { item ->
            val obj = item as? Map<String, Any?> ?: return@mapNotNull null
            val pkg = obj.str("id")?.trim().orEmpty()
            val url = obj.str("url")?.trim().orEmpty()
            if (pkg.isEmpty() || url.isEmpty()) return@mapNotNull null
            val key = pkg.lowercase()
            if (!seen.add(key)) return@mapNotNull null

            val name = obj.str("name")?.trim()?.takeIf { it.isNotEmpty() }
                ?: obj.str("author")?.trim()?.takeIf { it.isNotEmpty() }
                ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercaseChar() }

            val categories = obj.arr("categories")
                ?.mapNotNull { it?.toString()?.trim()?.takeIf { c -> c.isNotEmpty() } }
                .orEmpty()

            val compactJson = SimpleJson.stringify(
                linkedMapOf<String, Any?>(
                    "id" to pkg,
                    "url" to url,
                    "name" to name,
                    "categories" to categories
                ),
                pretty = false
            )

            ObtainiumPackEntry(
                packageId = pkg,
                name = name,
                url = url,
                categories = categories,
                rawAppJson = compactJson
            )
        }
    }

    /**
     * Maps an Obtainium pack entry to one or more launcher console IDs so newly added
     * community emulators from GitHub auto-appear under the right consoles.
     */
    fun inferConsoleIds(entry: ObtainiumPackEntry): List<String> {
        val pkg = entry.packageId.lowercase()
        val name = entry.name.lowercase()
        val cats = entry.categories.joinToString(" ").lowercase()
        val combined = "$pkg $name $cats"

        // Skip non-emulator frontends/utilities in the pack
        if ("obtainium" in combined || "syncthing" in combined || "es-de" in combined ||
            "daijisho" in combined || "beacon" in combined || "pegasus" in combined ||
            "retroarch" in pkg
        ) {
            return emptyList()
        }

        val matched = LinkedHashSet<String>()
        when {
            "azahar" in combined || "citra" in combined || "lime3ds" in combined ||
                "mandarine" in combined || "3ds" in cats -> matched.add("3ds")
            "melonds" in combined || "melondualds" in combined || "watermelon" in combined ||
                "widemelon" in combined || "drastic" in combined || "nds" in cats ||
                "nintendo ds" in combined -> matched.add("nds")
            "cemu" in combined || "wii u" in combined || "wiiu" in combined -> matched.add("wiiu")
            "dolphin" in combined -> {
                matched.add("gc")
                matched.add("wii")
            }
            "eden" in combined || "citron" in combined || "sudachi" in combined ||
                "kenji" in combined || "benji" in combined || "yuzu" in combined ||
                "suyu" in combined || "ryujinx" in combined || "switch" in cats -> matched.add("switch")
            "duckstation" in combined || "ps1" in cats || "psx" in cats -> matched.add("psx")
            "nethersx2" in combined || "aethersx2" in combined || "armsx2" in combined ||
                "pcsx2" in combined || "ps2" in cats -> matched.add("ps2")
            "ppsspp" in combined || "psp" in cats -> matched.add("psp")
            "vita3k" in combined || "vita" in cats -> matched.add("psvita")
            "rpcsx" in combined || "aps3e" in combined || "ps3" in cats -> matched.add("ps3")
            "flycast" in combined || "redream" in combined || "dreamcast" in cats -> matched.add("dreamcast")
            "yaba" in combined || "ymir" in combined || "saturn" in cats -> matched.add("saturn")
            "mupen" in combined || "m64plus" in combined || "n64" in cats -> matched.add("n64")
            "linkboy" in combined || "pizzaboygba" in pkg || "gba" in cats -> matched.add("gba")
            "pizzaboy" in pkg && "gba" !in pkg -> {
                matched.add("gb")
                matched.add("gbc")
            }
            "snes9x" in combined || "snes" in cats -> matched.add("snes")
            "nes.emu" in combined || "fceux" in combined -> matched.add("nes")
            "scummvm" in combined -> matched.add("scummvm")
            "dosbox" in combined || "magicbox" in pkg -> matched.add("dos")
            "winlator" in combined || "gamehub" in combined || "gamenative" in combined ||
                "micewine" in combined || "pluvia" in combined -> matched.add("windows")
        }
        return matched.toList()
    }

    /**
     * Infers the best launch strategy for a newly discovered Obtainium emulator.
     */
    fun inferLaunchStrategy(entry: ObtainiumPackEntry, consoleId: String): String {
        val combined = "${entry.packageId} ${entry.name}".lowercase()
        return when {
            "dolphin" in combined -> EmulatorLaunchMeta.STRATEGY_DOLPHIN
            "duckstation" in combined -> EmulatorLaunchMeta.STRATEGY_DUCKSTATION
            "nethersx2" in combined || "aethersx2" in combined || "armsx2" in combined ->
                EmulatorLaunchMeta.STRATEGY_AETHERSX2
            "ppsspp" in combined -> EmulatorLaunchMeta.STRATEGY_PPSSPP
            "melonds" in combined || "melondualds" in combined || "watermelon" in combined || "widemelon" in combined ->
                EmulatorLaunchMeta.STRATEGY_MELONDS
            "drastic" in combined -> EmulatorLaunchMeta.STRATEGY_DRASTIC
            "azahar" in combined || "citra" in combined || "lime3ds" in combined || "mandarine" in combined ->
                EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA
            "mupen" in combined || "m64plus" in combined -> EmulatorLaunchMeta.STRATEGY_M64PLUS
            "yaba" in combined -> EmulatorLaunchMeta.STRATEGY_YABA_SANSHIRO
            "cemu" in combined -> EmulatorLaunchMeta.STRATEGY_CEMU
            consoleId == "switch" -> EmulatorLaunchMeta.STRATEGY_SWITCH
            "vita3k" in combined -> EmulatorLaunchMeta.STRATEGY_VITA3K
            consoleId == "windows" -> EmulatorLaunchMeta.STRATEGY_PC_SHORTCUT
            "scummvm" in combined -> EmulatorLaunchMeta.STRATEGY_SCUMMVM
            "dosbox" in combined || "magicbox" in combined -> EmulatorLaunchMeta.STRATEGY_DOSBOX
            "it.dbtecno.pizzaboy" in combined || "com.pizzaemulators." in combined || "pizzaboy" in combined ->
                EmulatorLaunchMeta.STRATEGY_PIZZABOY
            else -> EmulatorLaunchMeta.STRATEGY_GENERIC_VIEW
        }
    }

    /**
     * Builds the target URI for tapping "Get":
     * - If Obtainium is installed AND a valid app URL/JSON is present, deep-links into Obtainium (`obtainium://app/<encodedJson>`).
     * - Otherwise falls back cleanly to the official GitHub / release URL in the browser.
     */
    fun buildGetTargetUri(
        downloadUrl: String?,
        packageId: String?,
        displayName: String,
        obtainiumAppJson: String?,
        isObtainiumInstalled: Boolean
    ): String? {
        val cleanUrl = downloadUrl?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?: return null
        if (!isObtainiumInstalled) return cleanUrl

        val appJson = obtainiumAppJson?.takeIf { it.isNotBlank() } ?: SimpleJson.stringify(
            linkedMapOf<String, Any?>(
                "id" to (packageId?.takeIf { it.isNotBlank() } ?: displayName.lowercase().replace(" ", ".")),
                "url" to cleanUrl,
                "name" to displayName
            ),
            pretty = false
        )
        val encoded = URLEncoder.encode(appJson, "UTF-8")
        return "obtainium://app/$encoded"
    }
}

/**
 * Fetches the latest Obtainium Emulation Pack JSON from GitHub Releases
 * with raw-branch fallback for resilience.
 */
class ObtainiumPackSyncService(
    private val okHttpClient: OkHttpClient
) {
    suspend fun fetchLatestPack(): Result<ObtainiumPackSyncResult> = withContext(Dispatchers.IO) {
        runCatching {
            val (releaseTag, packJson) = fetchFromLatestRelease()
                ?: fetchFromRawMainFallback()
                ?: error("Could not download Obtainium Emulation Pack from GitHub.")

            val entries = ObtainiumPackParser.parsePackJson(packJson)
            if (entries.isEmpty()) {
                error("Downloaded Obtainium Emulation Pack contained no emulator entries.")
            }

            ObtainiumPackSyncResult(
                entries = entries,
                releaseTag = releaseTag,
                rawSnapshotJson = packJson
            )
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun fetchFromLatestRelease(): Pair<String, String>? {
        val releaseReq = Request.Builder()
            .url("https://api.github.com/repos/RJNY/Obtainium-Emulation-Pack/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "AndroidRetroLauncher")
            .get()
            .build()

        val releaseBody = runCatching {
            okHttpClient.newCall(releaseReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            }
        }.getOrNull() ?: return null

        val root = runCatching { SimpleJson.parse(releaseBody) as? Map<String, Any?> }.getOrNull()
            ?: return null
        val tag = root.str("tag_name")?.takeIf { it.isNotBlank() } ?: "latest"
        val assets = root.arr("assets").orEmpty().mapNotNull { it as? Map<String, Any?> }

        val jsonAssetUrl = assets.firstOrNull { asset ->
            val name = asset.str("name")?.lowercase().orEmpty()
            name.endsWith(".json") && ("obtainium" in name || "emulation" in name)
        }?.str("browser_download_url")
            ?: assets.firstOrNull { asset ->
                asset.str("name")?.lowercase()?.endsWith(".json") == true
            }?.str("browser_download_url")
            ?: return null

        val downloaded = downloadText(jsonAssetUrl) ?: return null
        return tag to downloaded
    }

    private fun fetchFromRawMainFallback(): Pair<String, String>? {
        val candidates = listOf(
            "https://raw.githubusercontent.com/RJNY/Obtainium-Emulation-Pack/main/obtainium-emulation-pack-latest.json",
            "https://raw.githubusercontent.com/RJNY/Obtainium-Emulation-Pack/main/src/applications.json"
        )
        for (url in candidates) {
            val text = downloadText(url)
            if (!text.isNullOrBlank()) {
                return "main" to text
            }
        }
        return null
    }

    private fun downloadText(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "AndroidRetroLauncher")
            .get()
            .build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.string()
        }
    }.getOrNull()
}
