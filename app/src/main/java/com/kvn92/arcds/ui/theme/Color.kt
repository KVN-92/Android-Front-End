package com.kvn92.arcds.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * Semantic launcher colors backed by [LocalConsoleTheme] for OLED, Dark, and Light modes,
 * plus static accent/status colors and dedicated controller/keyboard palette tokens.
 */
object LauncherColors {
    // Static base palette tokens used by ConsoleThemeCatalog and unit tests
    val DarkBackground = Color(0xFF070A10)
    val DarkBackgroundElevated = Color(0xFF0C111B)
    val DarkSurface = Color(0xFF121926)
    val DarkSurfaceVariant = Color(0xFF1A2334)
    val DarkSurfaceHighlight = Color(0xFF233047)
    val DarkBorderSubtle = Color(0xFF2B3952)
    val DarkTextPrimary = Color(0xFFF1F5F9)
    val DarkTextSecondary = Color(0xFF94A3B8)
    val DarkTextMuted = Color(0xFF64748B)

    val LightBackground = Color(0xFFF2F5F9)
    val LightBackgroundElevated = Color(0xFFFFFFFF)
    val LightSurface = Color(0xFFE9EEF5)
    val LightSurfaceVariant = Color(0xFFDCE4EE)
    val LightSurfaceHighlight = Color(0xFFD0DBE8)
    val LightBorderSubtle = Color(0xFFCBD5E1)
    val LightTextPrimary = Color(0xFF0F172A)
    val LightTextStrong = Color(0xFF090E1A)
    val LightTextSecondary = Color(0xFF475569)
    val LightTextMuted = Color(0xFF64748B)

    // Reactive theme-aware getters so existing composable UI surfaces adapt across OLED / Dark / Light
    val Background: Color
        @Composable @ReadOnlyComposable get() = LocalConsoleTheme.current.background
    val BackgroundElevated: Color
        @Composable @ReadOnlyComposable get() = LocalConsoleTheme.current.backgroundElevated
    val Surface: Color
        @Composable @ReadOnlyComposable get() = LocalConsoleTheme.current.surface
    val SurfaceVariant: Color
        @Composable @ReadOnlyComposable get() = LocalConsoleTheme.current.surfaceVariant
    val SurfaceHighlight: Color
        @Composable @ReadOnlyComposable get() = LocalConsoleTheme.current.surfaceHighlight
    val BorderSubtle: Color
        @Composable @ReadOnlyComposable get() = LocalConsoleTheme.current.borderSubtle

    val GlassSurface: Color
        @Composable @ReadOnlyComposable get() = LocalConsoleTheme.current.glassSurface
    val GlassSurfaceStrong: Color
        @Composable @ReadOnlyComposable get() = LocalConsoleTheme.current.glassSurfaceStrong
    val GlassBorder: Color
        @Composable @ReadOnlyComposable get() = LocalConsoleTheme.current.glassBorder
    val GlassRimLight: Color
        @Composable @ReadOnlyComposable get() = LocalConsoleTheme.current.glassRimLight
    val ScrimDeep: Color
        @Composable @ReadOnlyComposable get() = LocalConsoleTheme.current.scrim

    val TextPrimary: Color
        @Composable @ReadOnlyComposable get() = LocalConsoleTheme.current.textPrimary
    val TextSecondary: Color
        @Composable @ReadOnlyComposable get() = LocalConsoleTheme.current.textSecondary
    val TextMuted: Color
        @Composable @ReadOnlyComposable get() = LocalConsoleTheme.current.textMuted

    // Fixed semantic accents & status colors (safe inside non-composable lambdas and tests)
    val FocusCyan = Color(0xFF38BDF8)
    val FocusCyanSoft = Color(0x3338BDF8)
    val AccentAmber = Color(0xFFF59E0B)
    val AccentAmberSoft = Color(0x2EF59E0B)
    val StatusGreen = Color(0xFF22C55E)
    val StatusRed = Color(0xFFEF4444)
    val OnLightAccent = Color(0xFF0A0D12)
}

/**
 * Centralized palette tokens for the on-screen Console Controller Keyboard and Virtual Gamepad
 * across OLED, Dark, and Light modes so input overlays never embed raw hex color literals.
 */
object LauncherControllerPalette {
    val DeckBackgroundTop = Color(0xF50B101A)
    val DeckBackgroundBottom = Color(0xFA070A11)
    val DeckOledBackground = Color(0xFA020306)
    val DeckLightBackground = Color(0xFAEAF0F7)
    val SimulatorBackdropTop = Color(0xFF04060A)
    val SimulatorBackdropMid = Color(0xFF090D14)
    val SimulatorBackdropBottom = Color(0xFF06090F)
    val SimulatorToggleSurface = Color(0xE60C111B)

    // Console Controller Keyboard keycaps & clipboard tray (Dark / OLED)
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

    // Console Controller Keyboard keycaps & clipboard tray (Light)
    val WellLightBg = Color(0xFFE3EAF3)
    val KeycapSurfaceLight = Color(0xFFFFFFFF)
    val KeycapUtilityLight = Color(0xFFDDE5F0)
    val KeycapSpaceLight = Color(0xFFF4F7FC)
    val KeycapNumberLight = Color(0xFFDCEBFA)
    val KeycapSymbolLight = Color(0xFFE0ECF7)
    val KeycapShiftLight = Color(0xFFFEF3C7)
    val KeycapBackspaceLight = Color(0xFFFEE2E2)
    val KeycapPopupLight = Color(0xFFFFFFFF)
    val KeycapGridShadowLight = Color(0x2E0F172A)
    val KeycapTextDefaultLight = Color(0xFF0F172A)
    val KeycapTextShiftLight = Color(0xFFB45309)
    val KeycapTextBackspaceLight = Color(0xFFBE123C)
    val KeycapTextSpaceLight = Color(0xFF334155)
    val KeycapTextNumberLight = Color(0xFF0369A1)
    val KeycapTextSymbolLight = Color(0xFF0E7490)
    val KeycapTextUtilityLight = Color(0xFF475569)
    val ClipboardTrayBgLight = Color(0xFFE8EEF6)
    val ClipboardCardBgLight = Color(0xFFFFFFFF)

    // Virtual Controller Strip chassis & tactile controls (Dark / OLED)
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

    // Virtual Controller Strip chassis & tactile controls (Light)
    val PadShellTopLight = Color(0xFFE8EEF5)
    val PadShellBottomLight = Color(0xFFDCE4EE)
    val PadButtonFillLight = Color(0xFFFFFFFF)
    val PadButtonBorderLight = Color(0xFFCBD5E1)
    val StickWellFillLight = Color(0xFFD3DCE8)
    val StickKnobTopLight = Color(0xFFFFFFFF)
    val StickKnobBottomLight = Color(0xFFDCE4EE)
}
