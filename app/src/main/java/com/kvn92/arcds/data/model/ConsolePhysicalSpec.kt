package com.kvn92.arcds.data.model

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Hardware form-factor grouping used by Console Menu "Console Type" sorting.
 */
enum class ConsoleHardwareCategory(val order: Int, val label: String) {
    HANDHELD(0, "Handheld"),
    HYBRID(1, "Hybrid"),
    HOME_CONSOLE(2, "Home Console"),
    ARCADE(3, "Arcade"),
    PC_OTHER(4, "PC & Other")
}

/**
 * Retail packaging material driving 3D box corner crispness, spine styling,
 * and right-edge clasp / jewel rib / cardboard flap rendering.
 */
enum class BoxCaseMaterial(val defaultCornerRadiusDp: Float) {
    CARDBOARD(3f),
    JEWEL_CASE(3f),
    LONGBOX_PLASTIC(4f),
    LONGBOX_CARDBOARD(3f),
    SNAP_LOCK(4f),
    CLAMSHELL(4f),
    DVD_KEEP_CASE(5f),
    BLU_RAY_CASE(5f),
    SWITCH_CASE(5f),
    DS_CLAMSHELL(5f),
    UMD_CASE(5f)
}

/**
 * Physical North American retail packaging dimensions (millimeters) and
 * authentic spine/case color tokens for a console platform.
 */
data class PhysicalBoxSpec(
    val consoleId: String,
    val widthMm: Float,
    val heightMm: Float,
    val depthMm: Float,
    val material: BoxCaseMaterial,
    val spineBackgroundArgb: Long,
    val spineTextArgb: Long,
    val spineAccentArgb: Long,
    val edgePlasticArgb: Long,
    val hardwareCategory: ConsoleHardwareCategory,
    val cornerRadiusDp: Float = material.defaultCornerRadiusDp
) {
    /** Width-to-height ratio of the physical front face. */
    val aspectRatio: Float
        get() = (widthMm / heightMm).coerceIn(0.50f, 1.85f)

    /** Depth-to-height ratio driving realistic 3D spine thickness. */
    val depthToHeightRatio: Float
        get() = (depthMm / heightMm).coerceIn(0.045f, 0.28f)

    /** True when the console box is wider than it is tall (e.g. N64, SNES). */
    val isLandscape: Boolean
        get() = aspectRatio > 1.05f
}

/**
 * Pure-Kotlin catalog of 55 retro and modern retail game box specifications,
 * brand/type sort keys, Smart Fit ratio checks, and 3D relative scaling.
 */
object ConsolePhysicalCatalog {

    private val DEFAULT_SPEC = PhysicalBoxSpec(
        consoleId = "default",
        widthMm = 135f,
        heightMm = 190f,
        depthMm = 15f,
        material = BoxCaseMaterial.DVD_KEEP_CASE,
        spineBackgroundArgb = 0xFF1F242D,
        spineTextArgb = 0xFFF2F5F9,
        spineAccentArgb = 0xFF60A5FA,
        edgePlasticArgb = 0xFF141820,
        hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
    )

    private val BRAND_PRIORITY: List<String> = listOf(
        "nintendo",
        "sony",
        "sega",
        "microsoft",
        "atari",
        "snk",
        "nec"
    )

    private val SPECS_BY_ID: Map<String, PhysicalBoxSpec> = listOf(
        // --- Nintendo Home Consoles ---
        PhysicalBoxSpec(
            consoleId = "nes",
            widthMm = 127f, heightMm = 178f, depthMm = 22f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF23252A,
            spineTextArgb = 0xFFE60012,
            spineAccentArgb = 0xFFB8BDC8,
            edgePlasticArgb = 0xFF181A1F,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "snes",
            widthMm = 178f, heightMm = 127f, depthMm = 29f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF1C1D22,
            spineTextArgb = 0xFFE5E7EB,
            spineAccentArgb = 0xFFE11D48,
            edgePlasticArgb = 0xFF2B2D35,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "n64",
            widthMm = 178f, heightMm = 127f, depthMm = 29f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF191C22,
            spineTextArgb = 0xFFF8FAFC,
            spineAccentArgb = 0xFF22C55E,
            edgePlasticArgb = 0xFF272B33,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "gc",
            widthMm = 135f, heightMm = 190f, depthMm = 15f,
            material = BoxCaseMaterial.DVD_KEEP_CASE,
            spineBackgroundArgb = 0xFF17181E,
            spineTextArgb = 0xFFF1F5F9,
            spineAccentArgb = 0xFF7C6CE0,
            edgePlasticArgb = 0xFF121318,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "wii",
            widthMm = 135f, heightMm = 190f, depthMm = 15f,
            material = BoxCaseMaterial.DVD_KEEP_CASE,
            spineBackgroundArgb = 0xFFF1F5F9,
            spineTextArgb = 0xFF1E293B,
            spineAccentArgb = 0xFF38BDF8,
            edgePlasticArgb = 0xFFE2E8F0,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "wiiu",
            widthMm = 135f, heightMm = 190f, depthMm = 15f,
            material = BoxCaseMaterial.DVD_KEEP_CASE,
            spineBackgroundArgb = 0xFF0EA5E9,
            spineTextArgb = 0xFFFFFFFF,
            spineAccentArgb = 0xFFBAE6FD,
            edgePlasticArgb = 0xFF0284C7,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "switch",
            widthMm = 105f, heightMm = 170f, depthMm = 11f,
            material = BoxCaseMaterial.SWITCH_CASE,
            spineBackgroundArgb = 0xFFE60012,
            spineTextArgb = 0xFFFFFFFF,
            spineAccentArgb = 0xFFFFB4B8,
            edgePlasticArgb = 0xFFDCE2EB,
            hardwareCategory = ConsoleHardwareCategory.HYBRID
        ),
        PhysicalBoxSpec(
            consoleId = "switch2",
            widthMm = 105f, heightMm = 170f, depthMm = 11f,
            material = BoxCaseMaterial.SWITCH_CASE,
            spineBackgroundArgb = 0xFFC8102E,
            spineTextArgb = 0xFFFFFFFF,
            spineAccentArgb = 0xFFFFC9CF,
            edgePlasticArgb = 0xFFD7DEE8,
            hardwareCategory = ConsoleHardwareCategory.HYBRID
        ),
        PhysicalBoxSpec(
            consoleId = "fds",
            widthMm = 100f, heightMm = 115f, depthMm = 12f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFFEAB308,
            spineTextArgb = 0xFF1F2937,
            spineAccentArgb = 0xFFDC2626,
            edgePlasticArgb = 0xFFFACC15,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        // --- Nintendo Handhelds ---
        PhysicalBoxSpec(
            consoleId = "gb",
            widthMm = 127f, heightMm = 127f, depthMm = 22f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFFCBD0C8,
            spineTextArgb = 0xFF1F2937,
            spineAccentArgb = 0xFF6B21A8,
            edgePlasticArgb = 0xFFB5BCB2,
            hardwareCategory = ConsoleHardwareCategory.HANDHELD
        ),
        PhysicalBoxSpec(
            consoleId = "gbc",
            widthMm = 127f, heightMm = 127f, depthMm = 22f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF4C1D95,
            spineTextArgb = 0xFFF8FAFC,
            spineAccentArgb = 0xFF22D3EE,
            edgePlasticArgb = 0xFF3B1575,
            hardwareCategory = ConsoleHardwareCategory.HANDHELD
        ),
        PhysicalBoxSpec(
            consoleId = "gba",
            widthMm = 127f, heightMm = 127f, depthMm = 22f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF312E81,
            spineTextArgb = 0xFFF8FAFC,
            spineAccentArgb = 0xFFA78BFA,
            edgePlasticArgb = 0xFF242166,
            hardwareCategory = ConsoleHardwareCategory.HANDHELD
        ),
        PhysicalBoxSpec(
            consoleId = "nds",
            widthMm = 137f, heightMm = 125f, depthMm = 15f,
            material = BoxCaseMaterial.DS_CLAMSHELL,
            spineBackgroundArgb = 0xFF2D3138,
            spineTextArgb = 0xFFF3F4F6,
            spineAccentArgb = 0xFFCBD5E1,
            edgePlasticArgb = 0xFF23262C,
            hardwareCategory = ConsoleHardwareCategory.HANDHELD
        ),
        PhysicalBoxSpec(
            consoleId = "3ds",
            widthMm = 137f, heightMm = 125f, depthMm = 14f,
            material = BoxCaseMaterial.DS_CLAMSHELL,
            spineBackgroundArgb = 0xFFF4F6FA,
            spineTextArgb = 0xFF1F2937,
            spineAccentArgb = 0xFFE60012,
            edgePlasticArgb = 0xFFE5E7EB,
            hardwareCategory = ConsoleHardwareCategory.HANDHELD
        ),
        PhysicalBoxSpec(
            consoleId = "virtualboy",
            widthMm = 127f, heightMm = 145f, depthMm = 30f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF1A0E12,
            spineTextArgb = 0xFFEF4444,
            spineAccentArgb = 0xFFDC2626,
            edgePlasticArgb = 0xFF2B1016,
            hardwareCategory = ConsoleHardwareCategory.HANDHELD
        ),
        PhysicalBoxSpec(
            consoleId = "pokemini",
            widthMm = 95f, heightMm = 120f, depthMm = 22f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFFFACC15,
            spineTextArgb = 0xFF1E3A8A,
            spineAccentArgb = 0xFFEF4444,
            edgePlasticArgb = 0xFFEAB308,
            hardwareCategory = ConsoleHardwareCategory.HANDHELD
        ),
        // --- Sony ---
        PhysicalBoxSpec(
            consoleId = "psx",
            widthMm = 142f, heightMm = 125f, depthMm = 10f,
            material = BoxCaseMaterial.JEWEL_CASE,
            spineBackgroundArgb = 0xFF1E222A,
            spineTextArgb = 0xFFF8FAFC,
            spineAccentArgb = 0xFF94A3B8,
            edgePlasticArgb = 0xFFD4DBE5,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "ps2",
            widthMm = 135f, heightMm = 190f, depthMm = 15f,
            material = BoxCaseMaterial.DVD_KEEP_CASE,
            spineBackgroundArgb = 0xFF0F2557,
            spineTextArgb = 0xFFFFFFFF,
            spineAccentArgb = 0xFF60A5FA,
            edgePlasticArgb = 0xFF111827,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "ps3",
            widthMm = 135f, heightMm = 171f, depthMm = 14f,
            material = BoxCaseMaterial.BLU_RAY_CASE,
            spineBackgroundArgb = 0xFF111827,
            spineTextArgb = 0xFFF9FAFB,
            spineAccentArgb = 0xFF38BDF8,
            edgePlasticArgb = 0xFFC5CDD8,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "psp",
            widthMm = 105f, heightMm = 177f, depthMm = 14f,
            material = BoxCaseMaterial.UMD_CASE,
            spineBackgroundArgb = 0xFF181B22,
            spineTextArgb = 0xFFF1F5F9,
            spineAccentArgb = 0xFFE2E8F0,
            edgePlasticArgb = 0xFFD9E0EA,
            hardwareCategory = ConsoleHardwareCategory.HANDHELD
        ),
        PhysicalBoxSpec(
            consoleId = "psvita",
            widthMm = 105f, heightMm = 136f, depthMm = 11f,
            material = BoxCaseMaterial.BLU_RAY_CASE,
            spineBackgroundArgb = 0xFF0057B8,
            spineTextArgb = 0xFFFFFFFF,
            spineAccentArgb = 0xFF93C5FD,
            edgePlasticArgb = 0xFF004799,
            hardwareCategory = ConsoleHardwareCategory.HANDHELD
        ),
        // --- Sega ---
        PhysicalBoxSpec(
            consoleId = "sg1000",
            widthMm = 127f, heightMm = 175f, depthMm = 20f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF1F2937,
            spineTextArgb = 0xFFF9FAFB,
            spineAccentArgb = 0xFFEF4444,
            edgePlasticArgb = 0xFF111827,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "sms",
            widthMm = 135f, heightMm = 190f, depthMm = 22f,
            material = BoxCaseMaterial.CLAMSHELL,
            spineBackgroundArgb = 0xFF1E242E,
            spineTextArgb = 0xFFF8FAFC,
            spineAccentArgb = 0xFFEF4444,
            edgePlasticArgb = 0xFF11151C,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "genesis",
            widthMm = 135f, heightMm = 190f, depthMm = 25f,
            material = BoxCaseMaterial.CLAMSHELL,
            spineBackgroundArgb = 0xFF14161B,
            spineTextArgb = 0xFFF8FAFC,
            spineAccentArgb = 0xFFEF4444,
            edgePlasticArgb = 0xFF0E1014,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "segacd",
            widthMm = 142f, heightMm = 215f, depthMm = 17f,
            material = BoxCaseMaterial.LONGBOX_PLASTIC,
            spineBackgroundArgb = 0xFF102A6B,
            spineTextArgb = 0xFFFFFFFF,
            spineAccentArgb = 0xFF60A5FA,
            edgePlasticArgb = 0xFF161B26,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "sega32x",
            widthMm = 135f, heightMm = 190f, depthMm = 28f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF16161A,
            spineTextArgb = 0xFFFACC15,
            spineAccentArgb = 0xFFF59E0B,
            edgePlasticArgb = 0xFF232329,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "saturn",
            widthMm = 142f, heightMm = 215f, depthMm = 17f,
            material = BoxCaseMaterial.LONGBOX_PLASTIC,
            spineBackgroundArgb = 0xFF181C26,
            spineTextArgb = 0xFFF8FAFC,
            spineAccentArgb = 0xFF38BDF8,
            edgePlasticArgb = 0xFF202530,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "dreamcast",
            widthMm = 142f, heightMm = 125f, depthMm = 10f,
            material = BoxCaseMaterial.JEWEL_CASE,
            spineBackgroundArgb = 0xFFF8FAFC,
            spineTextArgb = 0xFF1E293B,
            spineAccentArgb = 0xFFF97316,
            edgePlasticArgb = 0xFFD8DEE8,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "gamegear",
            widthMm = 102f, heightMm = 127f, depthMm = 20f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF181B24,
            spineTextArgb = 0xFFF8FAFC,
            spineAccentArgb = 0xFF3B82F6,
            edgePlasticArgb = 0xFF252A36,
            hardwareCategory = ConsoleHardwareCategory.HANDHELD
        ),
        // --- Microsoft ---
        PhysicalBoxSpec(
            consoleId = "xbox",
            widthMm = 135f, heightMm = 190f, depthMm = 15f,
            material = BoxCaseMaterial.DVD_KEEP_CASE,
            spineBackgroundArgb = 0xFF107C10,
            spineTextArgb = 0xFFFFFFFF,
            spineAccentArgb = 0xFF86EFAC,
            edgePlasticArgb = 0xFF16A34A,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "xbox360",
            widthMm = 135f, heightMm = 190f, depthMm = 15f,
            material = BoxCaseMaterial.DVD_KEEP_CASE,
            spineBackgroundArgb = 0xFF228B22,
            spineTextArgb = 0xFFFFFFFF,
            spineAccentArgb = 0xFFBBF7D0,
            edgePlasticArgb = 0xFF4ADE80,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        // --- Atari ---
        PhysicalBoxSpec(
            consoleId = "atari2600",
            widthMm = 135f, heightMm = 187f, depthMm = 24f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF2C1D18,
            spineTextArgb = 0xFFFB923C,
            spineAccentArgb = 0xFFEA580C,
            edgePlasticArgb = 0xFF3B261E,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "atari5200",
            widthMm = 135f, heightMm = 187f, depthMm = 24f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF1F242D,
            spineTextArgb = 0xFFFDE047,
            spineAccentArgb = 0xFFF97316,
            edgePlasticArgb = 0xFF2B313C,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "atari7800",
            widthMm = 135f, heightMm = 187f, depthMm = 24f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF27272A,
            spineTextArgb = 0xFFF8FAFC,
            spineAccentArgb = 0xFFEF4444,
            edgePlasticArgb = 0xFF3F3F46,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "atarilynx",
            widthMm = 115f, heightMm = 135f, depthMm = 24f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF18181B,
            spineTextArgb = 0xFFFB923C,
            spineAccentArgb = 0xFFFACC15,
            edgePlasticArgb = 0xFF27272A,
            hardwareCategory = ConsoleHardwareCategory.HANDHELD
        ),
        PhysicalBoxSpec(
            consoleId = "atarijaguar",
            widthMm = 135f, heightMm = 190f, depthMm = 30f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF1C1917,
            spineTextArgb = 0xFFF8FAFC,
            spineAccentArgb = 0xFFDC2626,
            edgePlasticArgb = 0xFF292524,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        // --- SNK ---
        PhysicalBoxSpec(
            consoleId = "neogeo",
            widthMm = 155f, heightMm = 210f, depthMm = 32f,
            material = BoxCaseMaterial.SNAP_LOCK,
            spineBackgroundArgb = 0xFF111318,
            spineTextArgb = 0xFFFBBF24,
            spineAccentArgb = 0xFF38BDF8,
            edgePlasticArgb = 0xFF0B0D11,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "neogeocd",
            widthMm = 142f, heightMm = 125f, depthMm = 10f,
            material = BoxCaseMaterial.JEWEL_CASE,
            spineBackgroundArgb = 0xFF17191E,
            spineTextArgb = 0xFFFBBF24,
            spineAccentArgb = 0xFF60A5FA,
            edgePlasticArgb = 0xFFD4DBE5,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "ngp",
            widthMm = 127f, heightMm = 127f, depthMm = 25f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF1E293B,
            spineTextArgb = 0xFFF8FAFC,
            spineAccentArgb = 0xFF38BDF8,
            edgePlasticArgb = 0xFF334155,
            hardwareCategory = ConsoleHardwareCategory.HANDHELD
        ),
        PhysicalBoxSpec(
            consoleId = "ngpc",
            widthMm = 127f, heightMm = 127f, depthMm = 25f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF1D4ED8,
            spineTextArgb = 0xFFF8FAFC,
            spineAccentArgb = 0xFFFACC15,
            edgePlasticArgb = 0xFF1E40AF,
            hardwareCategory = ConsoleHardwareCategory.HANDHELD
        ),
        // --- NEC ---
        PhysicalBoxSpec(
            consoleId = "pcengine",
            widthMm = 142f, heightMm = 125f, depthMm = 10f,
            material = BoxCaseMaterial.JEWEL_CASE,
            spineBackgroundArgb = 0xFF1F232A,
            spineTextArgb = 0xFFF97316,
            spineAccentArgb = 0xFFFACC15,
            edgePlasticArgb = 0xFFD5DCE6,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "pcenginecd",
            widthMm = 142f, heightMm = 125f, depthMm = 10f,
            material = BoxCaseMaterial.JEWEL_CASE,
            spineBackgroundArgb = 0xFF20242C,
            spineTextArgb = 0xFFFB923C,
            spineAccentArgb = 0xFF38BDF8,
            edgePlasticArgb = 0xFFD5DCE6,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        // --- Bandai / Coleco / Mattel / Panasonic ---
        PhysicalBoxSpec(
            consoleId = "wonderswan",
            widthMm = 95f, heightMm = 125f, depthMm = 20f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF262A34,
            spineTextArgb = 0xFFF1F5F9,
            spineAccentArgb = 0xFF94A3B8,
            edgePlasticArgb = 0xFF334155,
            hardwareCategory = ConsoleHardwareCategory.HANDHELD
        ),
        PhysicalBoxSpec(
            consoleId = "wonderswancolor",
            widthMm = 95f, heightMm = 125f, depthMm = 20f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF312E81,
            spineTextArgb = 0xFFF8FAFC,
            spineAccentArgb = 0xFF38BDF8,
            edgePlasticArgb = 0xFF3730A3,
            hardwareCategory = ConsoleHardwareCategory.HANDHELD
        ),
        PhysicalBoxSpec(
            consoleId = "colecovision",
            widthMm = 135f, heightMm = 185f, depthMm = 26f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF1F2937,
            spineTextArgb = 0xFFFDE047,
            spineAccentArgb = 0xFF38BDF8,
            edgePlasticArgb = 0xFF374151,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "intellivision",
            widthMm = 135f, heightMm = 187f, depthMm = 24f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF3B2A1E,
            spineTextArgb = 0xFFFDE68A,
            spineAccentArgb = 0xFFD97706,
            edgePlasticArgb = 0xFF4E3626,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        PhysicalBoxSpec(
            consoleId = "3do",
            widthMm = 142f, heightMm = 215f, depthMm = 22f,
            material = BoxCaseMaterial.LONGBOX_CARDBOARD,
            spineBackgroundArgb = 0xFF1B1E26,
            spineTextArgb = 0xFFF8FAFC,
            spineAccentArgb = 0xFFFACC15,
            edgePlasticArgb = 0xFF282D38,
            hardwareCategory = ConsoleHardwareCategory.HOME_CONSOLE
        ),
        // --- Arcade ---
        PhysicalBoxSpec(
            consoleId = "arcade",
            widthMm = 135f, heightMm = 190f, depthMm = 12f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF181A22,
            spineTextArgb = 0xFFFBBF24,
            spineAccentArgb = 0xFFEF4444,
            edgePlasticArgb = 0xFF262A36,
            hardwareCategory = ConsoleHardwareCategory.ARCADE
        ),
        // --- PC / Fantasy / Computers ---
        PhysicalBoxSpec(
            consoleId = "msx",
            widthMm = 135f, heightMm = 190f, depthMm = 24f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF1E293B,
            spineTextArgb = 0xFFF1F5F9,
            spineAccentArgb = 0xFF38BDF8,
            edgePlasticArgb = 0xFF334155,
            hardwareCategory = ConsoleHardwareCategory.PC_OTHER
        ),
        PhysicalBoxSpec(
            consoleId = "c64",
            widthMm = 150f, heightMm = 210f, depthMm = 32f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF3B2F2A,
            spineTextArgb = 0xFFF8FAFC,
            spineAccentArgb = 0xFF60A5FA,
            edgePlasticArgb = 0xFF4F3E37,
            hardwareCategory = ConsoleHardwareCategory.PC_OTHER
        ),
        PhysicalBoxSpec(
            consoleId = "amiga",
            widthMm = 155f, heightMm = 215f, depthMm = 32f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF1E293B,
            spineTextArgb = 0xFFF8FAFC,
            spineAccentArgb = 0xFFEC4899,
            edgePlasticArgb = 0xFF334155,
            hardwareCategory = ConsoleHardwareCategory.PC_OTHER
        ),
        PhysicalBoxSpec(
            consoleId = "pico8",
            widthMm = 128f, heightMm = 128f, depthMm = 8f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF1D2B53,
            spineTextArgb = 0xFFFF77A8,
            spineAccentArgb = 0xFF29ADFF,
            edgePlasticArgb = 0xFF000000,
            hardwareCategory = ConsoleHardwareCategory.HANDHELD
        ),
        PhysicalBoxSpec(
            consoleId = "dos",
            widthMm = 160f, heightMm = 210f, depthMm = 38f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF1C2029,
            spineTextArgb = 0xFFF3F4F6,
            spineAccentArgb = 0xFFF59E0B,
            edgePlasticArgb = 0xFF2C3240,
            hardwareCategory = ConsoleHardwareCategory.PC_OTHER
        ),
        PhysicalBoxSpec(
            consoleId = "scummvm",
            widthMm = 160f, heightMm = 210f, depthMm = 36f,
            material = BoxCaseMaterial.CARDBOARD,
            spineBackgroundArgb = 0xFF16241D,
            spineTextArgb = 0xFFBBF7D0,
            spineAccentArgb = 0xFF22C55E,
            edgePlasticArgb = 0xFF22362B,
            hardwareCategory = ConsoleHardwareCategory.PC_OTHER
        ),
        PhysicalBoxSpec(
            consoleId = "windows",
            widthMm = 135f, heightMm = 190f, depthMm = 15f,
            material = BoxCaseMaterial.DVD_KEEP_CASE,
            spineBackgroundArgb = 0xFF1D4ED8,
            spineTextArgb = 0xFFFFFFFF,
            spineAccentArgb = 0xFF93C5FD,
            edgePlasticArgb = 0xFF1E3A8A,
            hardwareCategory = ConsoleHardwareCategory.PC_OTHER
        )
    ).associateBy { it.consoleId }

    fun normalizeConsoleId(consoleId: String?): String =
        consoleId?.trim()?.lowercase()?.removePrefix("romm_").orEmpty()

    /**
     * Resolves the retail physical box spec for a console ID (accepts optional `romm_` prefix).
     */
    fun boxSpecFor(consoleId: String?): PhysicalBoxSpec =
        SPECS_BY_ID[normalizeConsoleId(consoleId)] ?: DEFAULT_SPEC

    /**
     * Hardware category used when sorting the Console Menu by Console Type.
     */
    fun categoryFor(consoleId: String?): ConsoleHardwareCategory =
        boxSpecFor(consoleId).hardwareCategory

    /**
     * Canonical brand sort key: major makers first
     * (Nintendo -> Sony -> Sega -> Microsoft -> Atari -> SNK -> NEC),
     * followed by remaining manufacturers alphabetically and "Various"/"PC" last.
     */
    fun brandSortKey(manufacturer: String?): Pair<Int, String> {
        val raw = manufacturer?.trim().orEmpty()
        val lower = raw.lowercase()
        if (lower.isEmpty() || lower == "various" || lower == "unknown") {
            return (BRAND_PRIORITY.size + 2) to "zzzz"
        }
        val majorIndex = BRAND_PRIORITY.indexOfFirst { brand ->
            lower == brand || lower.startsWith("$brand ") || lower.startsWith("$brand/")
        }
        if (majorIndex >= 0) {
            return majorIndex to BRAND_PRIORITY[majorIndex]
        }
        if (lower == "pc") {
            return (BRAND_PRIORITY.size + 1) to lower
        }
        return BRAND_PRIORITY.size to lower
    }

    /**
     * Resolves the morphed front-face aspect ratio so regional cover shapes (e.g. square JP PS1
     * vs tall NA PS1 longbox, or wide SNES vs vertical SFC) fill edge-to-edge with zero cropping.
     */
    fun resolveMorphedBoxAspect(
        spec: PhysicalBoxSpec,
        imageAspectRatio: Float?
    ): Float {
        val img = imageAspectRatio?.takeIf { it.isFinite() && it > 0.25f }
        return if (img != null) {
            img.coerceIn(0.45f, 2.05f)
        } else {
            spec.aspectRatio
        }
    }

    /**
     * Returns true when real-world retail packaging frames its paper cover sleeve inside a thin
     * molded outer plastic shell lip (DVD, Blu-ray, Switch, DS, Jewel, UMD, Clamshell, Snap-lock).
     * Cardboard boxes stay 100% full-bleed paperboard with zero outer lip.
     */
    fun hasOuterPlasticCaseLip(material: BoxCaseMaterial): Boolean = when (material) {
        BoxCaseMaterial.CARDBOARD,
        BoxCaseMaterial.LONGBOX_CARDBOARD -> false
        BoxCaseMaterial.JEWEL_CASE,
        BoxCaseMaterial.LONGBOX_PLASTIC,
        BoxCaseMaterial.SNAP_LOCK,
        BoxCaseMaterial.CLAMSHELL,
        BoxCaseMaterial.DVD_KEEP_CASE,
        BoxCaseMaterial.BLU_RAY_CASE,
        BoxCaseMaterial.SWITCH_CASE,
        BoxCaseMaterial.DS_CLAMSHELL,
        BoxCaseMaterial.UMD_CASE -> true
    }

    /**
     * Real-world molded polypropylene / acrylic / paperboard shell color for a console's case lips
     * and opening/top/bottom physical 3D edges.
     */
    fun authenticCasePlasticArgb(
        consoleId: String?,
        material: BoxCaseMaterial
    ): Int {
        val id = normalizeConsoleId(consoleId)
        return when (id) {
            "xbox", "xbox360", "xboxone", "xboxseries" -> 0xFF16692C.toInt()
            "ps4", "ps5" -> 0xFF0E459E.toInt()
            "ps3" -> 0xFF8EA4BF.toInt()
            "switch", "switch2" -> 0xFF7D202A.toInt()
            "wii", "3ds", "n3ds" -> 0xFFE9EEF5.toInt()
            "wiiu" -> 0xFF008AD8.toInt()
            "ps2" -> 0xFF131929.toInt()
            "gc", "gamecube" -> 0xFF252830.toInt()
            "nds", "ds", "dsi" -> 0xFF22262F.toInt()
            "psx", "ps1", "dreamcast", "dc", "pce", "pcecd", "tg16", "tgcd", "neogeocd", "saturn_jp" ->
                0xFFB8C7D9.toInt()
            "psp" -> 0xFFB5C4D4.toInt()
            "genesis", "megadrive", "sms", "mastersystem", "neogeo", "neogeoaes", "segacd", "saturn", "32x" ->
                0xFF16181E.toInt()
            else -> when (material) {
                BoxCaseMaterial.CARDBOARD,
                BoxCaseMaterial.LONGBOX_CARDBOARD -> 0xFF7E766A.toInt()
                BoxCaseMaterial.JEWEL_CASE -> 0xFFB8C7D9.toInt()
                BoxCaseMaterial.UMD_CASE -> 0xFFB5C4D4.toInt()
                BoxCaseMaterial.CLAMSHELL,
                BoxCaseMaterial.SNAP_LOCK,
                BoxCaseMaterial.LONGBOX_PLASTIC -> 0xFF16181E.toInt()
                BoxCaseMaterial.SWITCH_CASE -> 0xFF7D202A.toInt()
                BoxCaseMaterial.BLU_RAY_CASE -> 0xFF0E459E.toInt()
                BoxCaseMaterial.DS_CLAMSHELL -> 0xFF22262F.toInt()
                BoxCaseMaterial.DVD_KEEP_CASE -> 0xFF1A1E28.toInt()
            }
        }
    }

    /**
     * Zero-crop cover policy: never blindly crops unknown covers (`imageAspectRatio == null`)
     * and only permits sub-pixel rounding crop within [tolerance] (default 1.5%) so retail
     * banners, ratings, and publisher logos are always preserved.
     */
    fun shouldUseCropSmartFit(
        imageAspectRatio: Float?,
        boxAspectRatio: Float,
        tolerance: Float = 0.015f
    ): Boolean {
        val img = imageAspectRatio?.takeIf { it.isFinite() && it > 0.05f } ?: return false
        val box = boxAspectRatio.takeIf { it.isFinite() && it > 0.05f } ?: return false
        val relDiff = abs(img - box) / box
        return relDiff <= tolerance
    }

    /**
     * Relative visual scale factor comparing a console's physical height against
     * a standard DVD keep case (190 mm), clamped to 0.68..1.08 so handheld boxes
     * stay crisp while DVD/longboxes stand visibly taller than jewel/N64/GB boxes.
     */
    fun relativeBoxScaleFactor(
        spec: PhysicalBoxSpec,
        referenceHeightMm: Float = 190f
    ): Float {
        if (referenceHeightMm <= 0f) return 1f
        return (spec.heightMm / referenceHeightMm).coerceIn(0.68f, 1.08f)
    }

    /** All registered console specs for unit tests and diagnostics. */
    fun allSpecs(): Collection<PhysicalBoxSpec> = SPECS_BY_ID.values
}

/**
 * Thread-safe bounded cache of decoded game cover aspect ratios keyed by image URL so
 * Carousel cards, Grid tiles, and 3D inspection boxes morph cleanly to each cover's true shape.
 */
object GameCoverAspectCache {
    private const val MAX_ENTRIES = 1024
    private val cache = ConcurrentHashMap<String, Float>()

    fun get(url: String?): Float? {
        val key = url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return cache[key]
    }

    fun put(url: String?, aspectRatio: Float) {
        val key = url?.trim()?.takeIf { it.isNotEmpty() } ?: return
        if (!aspectRatio.isFinite() || aspectRatio <= 0.2f || aspectRatio >= 4.0f) return
        if (cache.size >= MAX_ENTRIES && !cache.containsKey(key)) {
            cache.clear()
        }
        cache[key] = aspectRatio
    }

    fun clear() {
        cache.clear()
    }
}
