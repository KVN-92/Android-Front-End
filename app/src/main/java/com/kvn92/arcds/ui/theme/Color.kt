package com.kvn92.arcds.ui.theme

import androidx.compose.ui.graphics.Color

object LauncherColors {
    val Background = Color(0xFF070A10)
    val BackgroundElevated = Color(0xFF0C111B)
    val Surface = Color(0xFF121926)
    val SurfaceVariant = Color(0xFF1A2334)
    val SurfaceHighlight = Color(0xFF233047)
    val BorderSubtle = Color(0xFF2B3952)

    // Translucent frosted glass & optical rim tokens for Pass 3
    val GlassSurface = Color(0xCC111826)
    val GlassSurfaceStrong = Color(0xE60D131F)
    val GlassBorder = Color(0x3894A3B8)
    val GlassRimLight = Color(0x26FFFFFF)
    val ScrimDeep = Color(0xD905080E)

    val FocusCyan = Color(0xFF38BDF8)
    val FocusCyanSoft = Color(0x3338BDF8)
    val AccentAmber = Color(0xFFF59E0B)
    val AccentAmberSoft = Color(0x2EF59E0B)
    val StatusGreen = Color(0xFF22C55E)
    val StatusRed = Color(0xFFEF4444)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
    val OnLightAccent = Color(0xFF0A0D12)
}

/**
 * Centralized palette tokens for the on-screen Console Controller Keyboard and Virtual Gamepad
 * so input overlays never embed raw hex color literals inside drawing code.
 */
object LauncherControllerPalette {
    val DeckBackgroundTop = Color(0xF50B101A)
    val DeckBackgroundBottom = Color(0xFA070A11)
    val DeckOledBackground = Color(0xFA020306)
    val SimulatorBackdropTop = Color(0xFF04060A)
    val SimulatorBackdropMid = Color(0xFF090D14)
    val SimulatorBackdropBottom = Color(0xFF06090F)
    val SimulatorToggleSurface = Color(0xE60C111B)

    // Console Controller Keyboard keycaps & clipboard tray
    val KeycapSurface = Color(0xFF1C2230)
    val KeycapSurfaceOled = Color(0xFF161B24)
    val KeycapUtility = Color(0xFF101622)
    val KeycapUtilityOled = Color(0xFF0B0F17)
    val KeycapSpace = Color(0xFF161C28)
    val KeycapSpaceOled = Color(0xFF10151F)
    val KeycapNumber = Color(0xFF19304B)
    val KeycapNumberOled = Color(0xFF13253B)
    val KeycapSymbol = Color(0xFF152534)
    val KeycapSymbolOled = Color(0xFF101D29)
    val KeycapShift = Color(0xFF332712)
    val KeycapShiftOled = Color(0xFF281F0E)
    val KeycapBackspace = Color(0xFF381921)
    val KeycapBackspaceOled = Color(0xFF2C141A)
    val KeycapPopup = Color(0xFF1E293B)
    val KeycapGridShadow = Color(0xB8000000)
    val KeycapRimShiftActive = Color(0xCCFDE68A)
    val KeycapRimBackspace = Color(0x55FB7185)
    val KeycapRimShift = Color(0x44FCD34D)
    val KeycapTextDefault = Color(0xFFF4F7FC)
    val KeycapTextShift = Color(0xFFFCD34D)
    val KeycapTextBackspace = Color(0xFFFDA4AF)
    val KeycapTextSpace = Color(0xFFCBD5E1)
    val KeycapTextNumber = Color(0xFFBDE0FF)
    val KeycapTextSymbol = Color(0xFFCBE8FF)
    val KeycapTextUtility = Color(0xFFA9B8CF)
    val ClipboardTrayBg = Color(0xFF0C111A)
    val ClipboardTrayBgOled = Color(0xFF06090F)
    val ClipboardCardBg = Color(0xFF141B27)
    val ClipboardCardBgOled = Color(0xFF0A0E16)
    val WellOledBg = Color(0xFF080B12)

    // Virtual Controller Strip chassis & tactile controls
    val PadShellTop = Color(0xFF090C12)
    val PadShellBottom = Color(0xFF0E1219)
    val PadBezelLine = Color(0xFF232B3A)
    val PadHingeFill = Color(0xFF1A212E)
    val PadHingeBorder = Color(0xFF2E3749)
    val PadTriggerFill = Color(0xFF171D28)
    val PadShoulderFill = Color(0xFF1E2634)
    val PadButtonFill = Color(0xFF19202D)
    val PadButtonFillAlt = Color(0xFF1C2432)
    val PadCenterFill = Color(0xFF1A2230)
    val PadButtonBorder = Color(0xFF334056)
    val PadCenterBorder = Color(0xFF3A465D)
    val PadSpeakerFill = Color(0xFF05070A)
    val PadSpeakerBorder = Color(0xFF222A38)
    val StickWellFill = Color(0xFF070A0F)
    val StickKnobTop = Color(0xFF1F2735)
    val StickKnobBottom = Color(0xFF10151E)
    val StickKnobBorder = Color(0xFF3A455A)
    val FaceGreen = Color(0xFF34D399)
    val FaceRed = Color(0xFFF87171)
    val FaceBlue = Color(0xFF38BDF8)
    val FaceYellow = Color(0xFFFBBF24)
}

