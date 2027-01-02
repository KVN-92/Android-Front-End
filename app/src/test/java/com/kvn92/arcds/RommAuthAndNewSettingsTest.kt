package com.kvn92.arcds

import androidx.compose.ui.graphics.Color
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.system.BackupPreferencesSnapshot
import com.kvn92.arcds.core.system.ChangelogParser
import com.kvn92.arcds.core.system.LauncherBackupCodec
import com.kvn92.arcds.core.system.LauncherBackupPayload
import com.kvn92.arcds.core.system.LibraryQueryEngine
import com.kvn92.arcds.data.model.AnimatedBackgroundStyle
import com.kvn92.arcds.data.model.BuiltInLibraryFolderKind
import com.kvn92.arcds.data.model.ButtonGlyphStyle
import com.kvn92.arcds.data.model.ConsoleInfo
import com.kvn92.arcds.data.model.GameCollection
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.GameStorageSource
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.RommAuthMode
import com.kvn92.arcds.data.remote.RommAuthHelper
import com.kvn92.arcds.ui.components.ControllerGlyphSpecResolver
import com.kvn92.arcds.ui.components.CoverFlowDeckMath
import com.kvn92.arcds.ui.components.GlyphVectorIcon
import com.kvn92.arcds.ui.components.PhysicalGlyphShape
import com.kvn92.arcds.ui.components.desaturateColor
import com.kvn92.arcds.viewmodel.LibraryPreviewCoverHelper
import com.kvn92.arcds.viewmodel.RommLoginNavigator
import com.kvn92.arcds.viewmodel.RommLoginSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RommAuthAndNewSettingsTest {

    @Test
    fun rommAuthHelperBuildsBasicHeaderAndParsesOAuthTokens() {
        assertEquals(
            "Basic QWxhZGRpbjpvcGVuIHNlc2FtZQ==",
            RommAuthHelper.buildBasicAuthHeader("Aladdin", "open sesame")
        )

        val pair = RommAuthHelper.parseOAuthTokenResponse(
            """{"access_token":"jwt_access_123","refresh_token":"jwt_refresh_456","token_type":"bearer"}"""
        )
        assertNotNull(pair)
        assertEquals("jwt_access_123", pair?.first)
        assertEquals("jwt_refresh_456", pair?.second)

        val noRefresh = RommAuthHelper.parseOAuthTokenResponse("""{"access_token":"only_access"}""")
        assertEquals("only_access" to null, noRefresh)

        assertNull(RommAuthHelper.parseOAuthTokenResponse("""{"token_type":"bearer"}"""))
        assertNull(RommAuthHelper.parseOAuthTokenResponse("not-json"))
    }

    @Test
    fun rommLoginNavigatorSwitchesTabsAndSkipsUsernameInTokenMode() {
        // LB/RB switches between Account and API Token modes
        val toToken = RommLoginNavigator.step(
            current = RommLoginSlot.TAB_ACCOUNT,
            command = ControllerCommand.NEXT_HUB,
            authMode = RommAuthMode.ACCOUNT,
            hasClear = true
        )
        assertEquals(RommLoginSlot.TAB_TOKEN, toToken.nextSlot)
        assertEquals(RommAuthMode.API_TOKEN, toToken.nextAuthMode)

        val backToAccount = RommLoginNavigator.step(
            current = RommLoginSlot.TAB_TOKEN,
            command = ControllerCommand.PREV_HUB,
            authMode = RommAuthMode.API_TOKEN,
            hasClear = true
        )
        assertEquals(RommLoginSlot.TAB_ACCOUNT, backToAccount.nextSlot)
        assertEquals(RommAuthMode.ACCOUNT, backToAccount.nextAuthMode)

        // Account mode includes USERNAME between SERVER_URL and SECRET_FIELD
        assertEquals(
            RommLoginSlot.USERNAME,
            RommLoginNavigator.step(
                current = RommLoginSlot.SERVER_URL,
                command = ControllerCommand.MOVE_DOWN,
                authMode = RommAuthMode.ACCOUNT,
                hasClear = false
            ).nextSlot
        )
        assertEquals(
            RommLoginSlot.SECRET_FIELD,
            RommLoginNavigator.step(
                current = RommLoginSlot.USERNAME,
                command = ControllerCommand.MOVE_DOWN,
                authMode = RommAuthMode.ACCOUNT,
                hasClear = false
            ).nextSlot
        )

        // API Token mode skips USERNAME completely
        assertEquals(
            RommLoginSlot.SECRET_FIELD,
            RommLoginNavigator.step(
                current = RommLoginSlot.SERVER_URL,
                command = ControllerCommand.MOVE_DOWN,
                authMode = RommAuthMode.API_TOKEN,
                hasClear = false
            ).nextSlot
        )
        assertEquals(
            RommLoginSlot.SERVER_URL,
            RommLoginNavigator.step(
                current = RommLoginSlot.SECRET_FIELD,
                command = ControllerCommand.MOVE_UP,
                authMode = RommAuthMode.API_TOKEN,
                hasClear = false
            ).nextSlot
        )
        // LB from USERNAME in Account mode moves straight to SECRET_FIELD when switching to Token mode
        val skipUserOnSwitch = RommLoginNavigator.step(
            current = RommLoginSlot.USERNAME,
            command = ControllerCommand.NEXT_HUB,
            authMode = RommAuthMode.ACCOUNT,
            hasClear = true
        )
        assertEquals(RommLoginSlot.SECRET_FIELD, skipUserOnSwitch.nextSlot)
        assertEquals(RommAuthMode.API_TOKEN, skipUserOnSwitch.nextAuthMode)
    }

    @Test
    fun glyphAndBackgroundEnumsHaveExpectedCountsAndDefaults() {
        assertEquals(4, ButtonGlyphStyle.entries.size)
        assertEquals(ButtonGlyphStyle.AYN, ButtonGlyphStyle.entries.first())

        assertEquals(18, AnimatedBackgroundStyle.entries.size)
        assertEquals(AnimatedBackgroundStyle.DUAL_SPOTLIGHTS, AnimatedBackgroundStyle.entries.first())
        assertTrue(AnimatedBackgroundStyle.OBSIDIAN_MIST in AnimatedBackgroundStyle.entries)
        assertTrue(AnimatedBackgroundStyle.MONOLITH_TOWERS in AnimatedBackgroundStyle.entries)
        assertTrue(AnimatedBackgroundStyle.LIQUID_MESH in AnimatedBackgroundStyle.entries)
        assertTrue(AnimatedBackgroundStyle.SONIC_RIPPLE_RINGS in AnimatedBackgroundStyle.entries)
        assertTrue(AnimatedBackgroundStyle.PRISM_CUBES in AnimatedBackgroundStyle.entries)
        assertTrue(AnimatedBackgroundStyle.RETRO_PIXEL_CASCADE in AnimatedBackgroundStyle.entries)
        assertTrue(AnimatedBackgroundStyle.TOPOGRAPHIC_CONTOURS in AnimatedBackgroundStyle.entries)
        assertEquals(2, com.kvn92.arcds.data.model.BackgroundMotionMode.entries.size)
        assertEquals(AnimatedBackgroundStyle.DUAL_SPOTLIGHTS, AnimatedBackgroundStyle.fromStored("THEME_DEFAULT"))

        assertEquals(4, com.kvn92.arcds.data.model.ConsoleLogoVariant.entries.size)

        val defaults = com.kvn92.arcds.data.local.LauncherPreferences()
        assertEquals(com.kvn92.arcds.data.model.ConsoleThemePack.DARK, defaults.themePack)
        assertEquals(AnimatedBackgroundStyle.DUAL_SPOTLIGHTS, defaults.animatedBackground)
        assertEquals(com.kvn92.arcds.data.model.BackgroundMotionMode.ANIMATED, defaults.backgroundMotionMode)
        assertEquals(
            com.kvn92.arcds.data.model.ConsoleLogoVariant.AUTO,
            defaults.consoleLogoVariant
        )

        val sigCyan = Color(0xFF38BDF8)
        assertEquals(sigCyan, com.kvn92.arcds.ui.theme.ConsolePlatformPalette.spotlightStyleForConsoleOrSignature(null).primaryAccent)
        assertEquals(sigCyan, com.kvn92.arcds.ui.theme.ConsolePlatformPalette.spotlightStyleForConsoleOrSignature("").primaryAccent)
        assertEquals(sigCyan, com.kvn92.arcds.ui.theme.ConsolePlatformPalette.spotlightStyleForConsoleOrSignature("folder_all").primaryAccent)
        assertEquals(sigCyan, com.kvn92.arcds.ui.theme.ConsolePlatformPalette.spotlightStyleForConsoleOrSignature("hub_settings").primaryAccent)
        assertEquals(
            com.kvn92.arcds.ui.theme.ConsolePlatformPalette.forConsoleId("n64").primaryAccent,
            com.kvn92.arcds.ui.theme.ConsolePlatformPalette.spotlightStyleForConsoleOrSignature("n64").primaryAccent
        )
        assertEquals(
            com.kvn92.arcds.ui.theme.ConsolePlatformPalette.forConsoleId("ps2").primaryAccent,
            com.kvn92.arcds.ui.theme.ConsolePlatformPalette.spotlightStyleForConsoleOrSignature("ps2").primaryAccent
        )

        // BackdropLayerPolicy resolves OFF to null, keeps every visual style intact, and strictly suppresses animated backgrounds over game art
        assertEquals(
            null,
            com.kvn92.arcds.ui.components.BackdropLayerPolicy.resolveStyle(AnimatedBackgroundStyle.OFF)
        )
        assertEquals(
            AnimatedBackgroundStyle.MONOLITH_TOWERS,
            com.kvn92.arcds.ui.components.BackdropLayerPolicy.resolveStyle(AnimatedBackgroundStyle.MONOLITH_TOWERS)
        )
        AnimatedBackgroundStyle.entries.filter { it != AnimatedBackgroundStyle.OFF }.forEach { style ->
            val phase = com.kvn92.arcds.ui.components.BackdropLayerPolicy.staticKeyframePhaseFor(style)
            assertTrue("Static phase for $style should be in 0..1", phase in 0f..1f)
        }
        val oledPal = com.kvn92.arcds.ui.components.BackdropThemePalette.resolve(
            com.kvn92.arcds.data.model.ConsoleThemePack.OLED,
            androidx.compose.ui.graphics.Color(0xFF38BDF8),
            androidx.compose.ui.graphics.Color(0xFFF59E0B)
        )
        assertEquals(0f, oledPal.washMultiplier, 0.001f)
        val lightPal = com.kvn92.arcds.ui.components.BackdropThemePalette.resolve(
            com.kvn92.arcds.data.model.ConsoleThemePack.LIGHT,
            androidx.compose.ui.graphics.Color(0xFF38BDF8),
            androidx.compose.ui.graphics.Color(0xFFF59E0B)
        )
        assertTrue(lightPal.isLight)
        assertTrue(lightPal.washMultiplier in 0.1f..0.9f)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF0F172A), lightPal.highlightColor)

        // AUTO resolves White on OLED, Colored on Dark, Black on Light with smart contrast outlines only when paired low-contrast
        val autoOled = com.kvn92.arcds.ui.components.ConsoleBundledArtwork.resolveLogoRenderSpec(
            variant = com.kvn92.arcds.data.model.ConsoleLogoVariant.AUTO,
            themePack = com.kvn92.arcds.data.model.ConsoleThemePack.OLED,
            consoleId = "snes"
        )
        assertEquals(com.kvn92.arcds.data.model.ConsoleLogoVariant.WHITE, autoOled.effectiveVariant)
        assertEquals(com.kvn92.arcds.ui.components.ConsoleBundledArtwork.LogoContrastOutline.NONE, autoOled.outline)

        val autoDark = com.kvn92.arcds.ui.components.ConsoleBundledArtwork.resolveLogoRenderSpec(
            variant = com.kvn92.arcds.data.model.ConsoleLogoVariant.AUTO,
            themePack = com.kvn92.arcds.data.model.ConsoleThemePack.DARK,
            consoleId = "nes"
        )
        assertEquals(com.kvn92.arcds.data.model.ConsoleLogoVariant.COLORED, autoDark.effectiveVariant)
        assertEquals(com.kvn92.arcds.ui.components.ConsoleBundledArtwork.LogoContrastOutline.THIN_WHITE, autoDark.outline)

        val autoDarkInk = com.kvn92.arcds.ui.components.ConsoleBundledArtwork.resolveLogoRenderSpec(
            variant = com.kvn92.arcds.data.model.ConsoleLogoVariant.AUTO,
            themePack = com.kvn92.arcds.data.model.ConsoleThemePack.DARK,
            consoleId = "snes"
        )
        assertEquals(com.kvn92.arcds.data.model.ConsoleLogoVariant.COLORED, autoDarkInk.effectiveVariant)
        assertEquals(com.kvn92.arcds.ui.components.ConsoleBundledArtwork.LogoContrastOutline.THIN_WHITE, autoDarkInk.outline)

        val autoLight = com.kvn92.arcds.ui.components.ConsoleBundledArtwork.resolveLogoRenderSpec(
            variant = com.kvn92.arcds.data.model.ConsoleLogoVariant.AUTO,
            themePack = com.kvn92.arcds.data.model.ConsoleThemePack.LIGHT,
            consoleId = "snes"
        )
        assertEquals(com.kvn92.arcds.data.model.ConsoleLogoVariant.BLACK, autoLight.effectiveVariant)
        assertEquals(com.kvn92.arcds.ui.components.ConsoleBundledArtwork.LogoContrastOutline.NONE, autoLight.outline)

        val whiteOnLight = com.kvn92.arcds.ui.components.ConsoleBundledArtwork.resolveLogoRenderSpec(
            variant = com.kvn92.arcds.data.model.ConsoleLogoVariant.WHITE,
            themePack = com.kvn92.arcds.data.model.ConsoleThemePack.LIGHT,
            consoleId = "snes"
        )
        assertEquals(com.kvn92.arcds.ui.components.ConsoleBundledArtwork.LogoContrastOutline.THIN_BLACK, whiteOnLight.outline)
        assertEquals(null, whiteOnLight.colorFilter)

        val blackOnDark = com.kvn92.arcds.ui.components.ConsoleBundledArtwork.resolveLogoRenderSpec(
            variant = com.kvn92.arcds.data.model.ConsoleLogoVariant.BLACK,
            themePack = com.kvn92.arcds.data.model.ConsoleThemePack.DARK,
            consoleId = "snes"
        )
        assertEquals(com.kvn92.arcds.ui.components.ConsoleBundledArtwork.LogoContrastOutline.THIN_WHITE, blackOnDark.outline)
        assertEquals(null, blackOnDark.colorFilter)

        assertEquals(
            null,
            com.kvn92.arcds.ui.components.ConsoleBundledArtwork.resolveLogoColorFilter(
                variant = com.kvn92.arcds.data.model.ConsoleLogoVariant.COLORED,
                isFolderWordmark = false,
                hasCustomLogo = false,
                accent = androidx.compose.ui.graphics.Color(0xFF38BDF8),
                consoleId = "snes",
                onLightSurface = true
            )
        )
        assertTrue(com.kvn92.arcds.ui.components.BackdropLayerPolicy.shouldShowAnimatedBackground(null))
        assertTrue(com.kvn92.arcds.ui.components.BackdropLayerPolicy.shouldShowAnimatedBackground("   "))
        assertFalse(
            "Animated background must NEVER draw when background game art is active",
            com.kvn92.arcds.ui.components.BackdropLayerPolicy.shouldShowAnimatedBackground("https://romm.local/hero.jpg")
        )
        assertFalse(
            "Animated background must NEVER draw when local game box/hero art is active",
            com.kvn92.arcds.ui.components.BackdropLayerPolicy.shouldShowAnimatedBackground("file:///roms/snes/media/zelda.png")
        )
    }

    @Test
    fun backupCodecRoundTripsNewNonSecretFieldsAndExcludesSecrets() {
        val snapshot = BackupPreferencesSnapshot(
            screenMode = "DUAL_SCREEN",
            swapDisplays = false,
            hapticsEnabled = true,
            hapticsIntensity = 0.85f,
            includePrereleases = true,
            rommBaseUrl = "https://romm.local",
            rommUsername = "playerOne",
            rommAuthMode = RommAuthMode.API_TOKEN.name,
            raUsername = "raUser",
            themePack = com.kvn92.arcds.data.model.ConsoleThemePack.LIGHT.name,
            animatedBackground = AnimatedBackgroundStyle.AURORA_CURTAINS.name,
            backgroundMotionMode = com.kvn92.arcds.data.model.BackgroundMotionMode.STATIC.name,
            consoleLogoVariant = com.kvn92.arcds.data.model.ConsoleLogoVariant.BLACK.name,
            buttonGlyphStyle = ButtonGlyphStyle.PLAYSTATION.name,
            keyboardDualThumbMode = true
        )
        val payload = LauncherBackupPayload(
            exportedAtEpochMs = 1766700000000L,
            appVersionName = "0.1.0-alpha.28",
            preferences = snapshot,
            emulatorDefaults = emptyMap(),
            games = emptyList(),
            appShortcuts = emptyList()
        )
        val encoded = LauncherBackupCodec.encode(payload)
        assertFalse("Password must never be exported", encoded.contains("rommPassword", ignoreCase = true))
        assertFalse("API token must never be exported", encoded.contains("rommApiToken", ignoreCase = true))

        val decoded = LauncherBackupCodec.decode(encoded).getOrThrow()
        assertEquals(com.kvn92.arcds.data.model.ConsoleThemePack.LIGHT.name, decoded.preferences.themePack)
        assertEquals(AnimatedBackgroundStyle.AURORA_CURTAINS.name, decoded.preferences.animatedBackground)
        assertEquals(com.kvn92.arcds.data.model.BackgroundMotionMode.STATIC.name, decoded.preferences.backgroundMotionMode)
        assertEquals(
            com.kvn92.arcds.data.model.ConsoleLogoVariant.BLACK.name,
            decoded.preferences.consoleLogoVariant
        )
        assertEquals(ButtonGlyphStyle.PLAYSTATION.name, decoded.preferences.buttonGlyphStyle)
        assertEquals(0.85f, decoded.preferences.hapticsIntensity, 0.001f)
        assertTrue(decoded.preferences.keyboardDualThumbMode)
        assertEquals(RommAuthMode.API_TOKEN.name, decoded.preferences.rommAuthMode)
        assertEquals("playerOne", decoded.preferences.rommUsername)
    }

    @Test
    fun coverFlowDeckMathProducesSymmetricFannedGeometryAndWindowClamping() {
        // Neat 1:1 3D square proportions
        assertEquals(1f, CoverFlowDeckMath.CARD_ASPECT_RATIO, 0.001f)

        // Concave curved 3D tilt symmetry and sign convention (left +30..+36°, center = 0°, right -30..-36°)
        assertEquals(0f, CoverFlowDeckMath.rotationYDegrees(0f), 0.001f)
        assertEquals(15f, CoverFlowDeckMath.rotationYDegrees(-0.5f), 0.001f)
        assertEquals(30f, CoverFlowDeckMath.rotationYDegrees(-1f), 0.001f)
        assertEquals(36f, CoverFlowDeckMath.rotationYDegrees(-5f), 0.001f)
        assertEquals(-30f, CoverFlowDeckMath.rotationYDegrees(1f), 0.001f)
        assertEquals(
            -CoverFlowDeckMath.rotationYDegrees(2.5f),
            CoverFlowDeckMath.rotationYDegrees(-2.5f),
            0.001f
        )
        assertEquals(0f, CoverFlowDeckMath.rotationYDegrees(-2f, reduceMotion = true), 0.001f)
        assertEquals(0f, CoverFlowDeckMath.rotationYDegrees(2f, reduceMotion = true), 0.001f)

        // Strong hero scale contrast across 6 wing cards per side: 1.30 -> 0.68 -> 0.56 -> 0.46 -> 0.38 -> 0.31 -> 0.25 -> 0.20
        assertEquals(1.30f, CoverFlowDeckMath.scale(0f), 0.001f)
        assertEquals(0.68f, CoverFlowDeckMath.scale(1f), 0.001f)
        assertEquals(0.56f, CoverFlowDeckMath.scale(2f), 0.001f)
        assertEquals(0.46f, CoverFlowDeckMath.scale(3f), 0.001f)
        assertEquals(0.38f, CoverFlowDeckMath.scale(4f), 0.001f)
        assertEquals(0.31f, CoverFlowDeckMath.scale(5f), 0.001f)
        assertEquals(0.25f, CoverFlowDeckMath.scale(6f), 0.001f)
        assertEquals(0.20f, CoverFlowDeckMath.scale(7f), 0.001f)
        assertTrue(CoverFlowDeckMath.scale(0f) > CoverFlowDeckMath.scale(1f))
        assertTrue(CoverFlowDeckMath.scale(5f) > CoverFlowDeckMath.scale(6f))
        assertTrue(CoverFlowDeckMath.scale(6f) > CoverFlowDeckMath.scale(7f))

        // Soft-color wings (~58% saturation) blooming to 100% full color at hero center
        assertEquals(1.0f, CoverFlowDeckMath.colorSaturation(0f), 0.001f)
        assertEquals(0.79f, CoverFlowDeckMath.colorSaturation(0.5f), 0.001f)
        assertEquals(0.79f, CoverFlowDeckMath.colorSaturation(-0.5f), 0.001f)
        assertEquals(0.58f, CoverFlowDeckMath.colorSaturation(1f), 0.001f)
        assertEquals(0.58f, CoverFlowDeckMath.colorSaturation(-1f), 0.001f)
        assertEquals(0.58f, CoverFlowDeckMath.colorSaturation(3f), 0.001f)
        assertEquals(0.58f, CoverFlowDeckMath.colorSaturation(-3f), 0.001f)

        // 13-card edge-to-edge spacing: -5..+5 fit inside [-400, +400], ±6 gently bleeds off edge, ±7 waits off-screen
        val containerW = 800f
        val cardW = (containerW * CoverFlowDeckMath.HERO_MAX_WIDTH_FRACTION) / CoverFlowDeckMath.HERO_SCALE
        assertEquals(0f, CoverFlowDeckMath.translationXPx(0f, containerW, cardW), 0.001f)
        val positions = (-7..7).map { CoverFlowDeckMath.translationXPx(it.toFloat(), containerW, cardW) }
        for (i in 0 until positions.lastIndex) {
            assertTrue("translationX must be strictly increasing", positions[i] < positions[i + 1])
        }
        for (delta in -5..5) {
            val tx = CoverFlowDeckMath.translationXPx(delta.toFloat(), containerW, cardW)
            assertTrue("Expected card $delta inside viewport bounds", tx in -400f..400f)
        }
        assertTrue(
            "Expected slot +6 gently beyond right edge",
            CoverFlowDeckMath.translationXPx(6f, containerW, cardW) > 400f
        )
        assertTrue(
            "Expected slot -6 gently beyond left edge",
            CoverFlowDeckMath.translationXPx(-6f, containerW, cardW) < -400f
        )
        assertEquals(
            CoverFlowDeckMath.translationXPx(1f, containerW, cardW),
            CoverFlowDeckMath.dragPixelsPerCard(containerW, cardW),
            0.001f
        )

        // Window clamping (center ±7 max: 6 visible per side + 1 off-screen buffer per side)
        assertEquals(IntRange.EMPTY, CoverFlowDeckMath.visibleIndexRange(0, 0))
        assertEquals(0..7, CoverFlowDeckMath.visibleIndexRange(0, 20))
        assertEquals(3..17, CoverFlowDeckMath.visibleIndexRange(10, 20))
        assertEquals(12..19, CoverFlowDeckMath.visibleIndexRange(19, 20))

        // 100% solid opaque cards (alpha = 1f) + progressive dark scrim dimming outward
        for (delta in 0..7) {
            assertEquals(1.00f, CoverFlowDeckMath.layerAlpha(delta.toFloat()), 0.001f)
        }

        assertEquals(0f, CoverFlowDeckMath.dimScrimAlpha(0f), 0.001f)
        assertEquals(0.12f, CoverFlowDeckMath.dimScrimAlpha(1f), 0.001f)
        assertEquals(0.22f, CoverFlowDeckMath.dimScrimAlpha(2f), 0.001f)
        assertEquals(0.32f, CoverFlowDeckMath.dimScrimAlpha(3f), 0.001f)
        assertEquals(0.40f, CoverFlowDeckMath.dimScrimAlpha(4f), 0.001f)
        assertEquals(0.46f, CoverFlowDeckMath.dimScrimAlpha(5f), 0.001f)
        assertEquals(0.52f, CoverFlowDeckMath.dimScrimAlpha(6f), 0.001f)

        // Icons stay flat 1:1 with card (no unfocused zoom or parallax drift)
        assertEquals(1.0f, CoverFlowDeckMath.artworkZoomScale(0f), 0.001f)
        assertEquals(1.0f, CoverFlowDeckMath.artworkZoomScale(-1f), 0.001f)
        assertEquals(1.0f, CoverFlowDeckMath.artworkZoomScale(3f), 0.001f)
        assertEquals(0f, CoverFlowDeckMath.artworkParallaxPx(0f, cardW), 0.001f)
        assertEquals(0f, CoverFlowDeckMath.artworkParallaxPx(2f, cardW), 0.001f)

        assertEquals(0f, CoverFlowDeckMath.slabEdgeThicknessPx(0f, 11f), 0.001f)
        assertEquals(8.58f, CoverFlowDeckMath.slabEdgeThicknessPx(1f, 11f), 0.01f)
        assertEquals(11f, CoverFlowDeckMath.slabEdgeThicknessPx(-3f, 11f), 0.001f)
        assertEquals(0f, CoverFlowDeckMath.slabEdgeThicknessPx(1f, 11f, reduceMotion = true), 0.001f)

        // zIndex equals -abs(delta) / -abs(index - center), peaking at 0f and descending outward
        assertEquals(0f, CoverFlowDeckMath.zIndexFor(0f), 0.001f)
        assertEquals(-1.25f, CoverFlowDeckMath.zIndexFor(-1.25f), 0.001f)
        assertEquals(0f, CoverFlowDeckMath.zIndexFor(5, 5), 0.001f)
        assertEquals(-1f, CoverFlowDeckMath.zIndexFor(4, 5), 0.001f)
        assertEquals(-3f, CoverFlowDeckMath.zIndexFor(2, 5), 0.001f)
        assertEquals(CoverFlowDeckMath.zIndexFor(3, 5), CoverFlowDeckMath.zIndexFor(7, 5), 0.001f)

        // Optical logo normalization keeps compact, wide, and folder wordmarks balanced
        val (sw2W, sw2H) = com.kvn92.arcds.ui.components.CoverFlowLogoSizing.computeBoxDp(1.11f, false)
        assertEquals(54f, sw2H, 0.5f)
        assertTrue(sw2W in 55f..65f)
        val (satW, satH) = com.kvn92.arcds.ui.components.CoverFlowLogoSizing.computeBoxDp(8.16f, false)
        assertEquals(232f, satW, 0.5f)
        assertTrue(satH in 26f..31f)
        val (allW, allH) = com.kvn92.arcds.ui.components.CoverFlowLogoSizing.computeBoxDp(7.98f, true)
        assertEquals(27f, allH, 0.5f)
        assertTrue(allW <= 240f)
        val (recW, recH) = com.kvn92.arcds.ui.components.CoverFlowLogoSizing.computeBoxDp(5.80f, true)
        assertEquals(allH, recH, 0.01f)
        assertTrue(recW < allW)
    }

    @Test
    fun controllerGlyphSpecResolverMapsRealWorldShapesColorsAndPairedSplits() {
        // Paired token splitting
        assertEquals(listOf("LB", "RB"), ControllerGlyphSpecResolver.resolveTokens("LB/RB", swapFaceButtons = false))
        assertEquals(listOf("LB", "RB"), ControllerGlyphSpecResolver.resolveTokens("L1/R1", swapFaceButtons = false))
        assertEquals(listOf("LB", "RB"), ControllerGlyphSpecResolver.resolveTokens("L/R", swapFaceButtons = false))
        assertEquals(listOf("LT", "RT"), ControllerGlyphSpecResolver.resolveTokens("LT/RT", swapFaceButtons = false))
        assertEquals(listOf("LT", "RT"), ControllerGlyphSpecResolver.resolveTokens("ZL/ZR", swapFaceButtons = false))
        assertEquals(listOf("L3", "R3"), ControllerGlyphSpecResolver.resolveTokens("L3/R3", swapFaceButtons = false))

        // Face button swap: swaps AYN/Nintendo printed labels, but NEVER double-swaps Xbox/PlayStation Confirm/Back
        assertEquals(listOf("B"), ControllerGlyphSpecResolver.resolveTokens("A", swapFaceButtons = true, style = ButtonGlyphStyle.AYN))
        assertEquals(listOf("A"), ControllerGlyphSpecResolver.resolveTokens("B", swapFaceButtons = true, style = ButtonGlyphStyle.AYN))
        assertEquals(listOf("Y"), ControllerGlyphSpecResolver.resolveTokens("X", swapFaceButtons = true, style = ButtonGlyphStyle.NINTENDO))
        assertEquals(listOf("X"), ControllerGlyphSpecResolver.resolveTokens("Y", swapFaceButtons = true, style = ButtonGlyphStyle.NINTENDO))
        assertEquals(listOf("A"), ControllerGlyphSpecResolver.resolveTokens("A", swapFaceButtons = true, style = ButtonGlyphStyle.XBOX))
        assertEquals(listOf("B"), ControllerGlyphSpecResolver.resolveTokens("B", swapFaceButtons = true, style = ButtonGlyphStyle.XBOX))
        assertEquals(listOf("A"), ControllerGlyphSpecResolver.resolveTokens("A", swapFaceButtons = true, style = ButtonGlyphStyle.PLAYSTATION))
        assertEquals(listOf("B"), ControllerGlyphSpecResolver.resolveTokens("B", swapFaceButtons = true, style = ButtonGlyphStyle.PLAYSTATION))

        // Exact physical 4-button diamond positions per console
        val nintendoDiamond = ControllerGlyphSpecResolver.faceDiamondFor(ButtonGlyphStyle.NINTENDO)
        assertEquals("X", nintendoDiamond.topToken)
        assertEquals("Y", nintendoDiamond.leftToken)
        assertEquals("A", nintendoDiamond.rightToken)
        assertEquals("B", nintendoDiamond.bottomToken)
        val aynDiamond = ControllerGlyphSpecResolver.faceDiamondFor(ButtonGlyphStyle.AYN)
        assertEquals(nintendoDiamond, aynDiamond)
        val xboxDiamond = ControllerGlyphSpecResolver.faceDiamondFor(ButtonGlyphStyle.XBOX)
        assertEquals("Y", xboxDiamond.topToken)
        assertEquals("X", xboxDiamond.leftToken)
        assertEquals("B", xboxDiamond.rightToken)
        assertEquals("A", xboxDiamond.bottomToken)
        val psDiamond = ControllerGlyphSpecResolver.faceDiamondFor(ButtonGlyphStyle.PLAYSTATION)
        assertEquals(xboxDiamond, psDiamond)

        // AYN default graphite matte caps + asymmetric shoulders
        val aynA = ControllerGlyphSpecResolver.resolveCap("A", ButtonGlyphStyle.AYN)
        assertEquals(PhysicalGlyphShape.FACE_ROUND, aynA.shape)
        assertEquals(0xFF2B313D, aynA.capTopColorHex)
        assertEquals(PhysicalGlyphShape.BUMPER_LEFT, ControllerGlyphSpecResolver.resolveCap("LB", ButtonGlyphStyle.AYN).shape)
        assertEquals(PhysicalGlyphShape.BUMPER_RIGHT, ControllerGlyphSpecResolver.resolveCap("RB", ButtonGlyphStyle.AYN).shape)
        assertEquals(PhysicalGlyphShape.TRIGGER_LEFT, ControllerGlyphSpecResolver.resolveCap("LT", ButtonGlyphStyle.AYN).shape)
        assertEquals(PhysicalGlyphShape.TRIGGER_RIGHT, ControllerGlyphSpecResolver.resolveCap("RT", ButtonGlyphStyle.AYN).shape)

        // Nintendo Super Famicom / SNES solid colored caps with white letters + molded +/- caps
        assertEquals(0xFFEF233C, ControllerGlyphSpecResolver.resolveCap("A", ButtonGlyphStyle.NINTENDO).capTopColorHex)
        assertEquals(0xFFEAB308, ControllerGlyphSpecResolver.resolveCap("B", ButtonGlyphStyle.NINTENDO).capTopColorHex)
        assertEquals(0xFF2563EB, ControllerGlyphSpecResolver.resolveCap("X", ButtonGlyphStyle.NINTENDO).capTopColorHex)
        assertEquals(0xFF16A34A, ControllerGlyphSpecResolver.resolveCap("Y", ButtonGlyphStyle.NINTENDO).capTopColorHex)
        assertEquals(PhysicalGlyphShape.NINTENDO_PLUS, ControllerGlyphSpecResolver.resolveCap("START", ButtonGlyphStyle.NINTENDO).shape)
        assertEquals(PhysicalGlyphShape.NINTENDO_MINUS, ControllerGlyphSpecResolver.resolveCap("SELECT", ButtonGlyphStyle.NINTENDO).shape)

        // PlayStation dark caps with colored icons + oval lozenges
        assertEquals(GlyphVectorIcon.PS_CROSS, ControllerGlyphSpecResolver.resolveCap("A", ButtonGlyphStyle.PLAYSTATION).vectorIcon)
        assertEquals(GlyphVectorIcon.PS_CIRCLE, ControllerGlyphSpecResolver.resolveCap("B", ButtonGlyphStyle.PLAYSTATION).vectorIcon)
        assertEquals(GlyphVectorIcon.PS_SQUARE, ControllerGlyphSpecResolver.resolveCap("X", ButtonGlyphStyle.PLAYSTATION).vectorIcon)
        assertEquals(GlyphVectorIcon.PS_TRIANGLE, ControllerGlyphSpecResolver.resolveCap("Y", ButtonGlyphStyle.PLAYSTATION).vectorIcon)
        assertEquals(0xFF60A5FA, ControllerGlyphSpecResolver.resolveCap("A", ButtonGlyphStyle.PLAYSTATION).contentColorHex)
        assertEquals(0xFFF87171, ControllerGlyphSpecResolver.resolveCap("B", ButtonGlyphStyle.PLAYSTATION).contentColorHex)
        assertEquals(0xFFF472B6, ControllerGlyphSpecResolver.resolveCap("X", ButtonGlyphStyle.PLAYSTATION).contentColorHex)
        assertEquals(0xFF34D399, ControllerGlyphSpecResolver.resolveCap("Y", ButtonGlyphStyle.PLAYSTATION).contentColorHex)
        assertEquals(PhysicalGlyphShape.PS_LOZENGE, ControllerGlyphSpecResolver.resolveCap("START", ButtonGlyphStyle.PLAYSTATION).shape)
        assertEquals(PhysicalGlyphShape.PS_LOZENGE, ControllerGlyphSpecResolver.resolveCap("SELECT", ButtonGlyphStyle.PLAYSTATION).shape)

        // Xbox Series dark matte caps with colored letters + round View/Menu icon caps
        val xboxA = ControllerGlyphSpecResolver.resolveCap("A", ButtonGlyphStyle.XBOX)
        val xboxB = ControllerGlyphSpecResolver.resolveCap("B", ButtonGlyphStyle.XBOX)
        val xboxX = ControllerGlyphSpecResolver.resolveCap("X", ButtonGlyphStyle.XBOX)
        val xboxY = ControllerGlyphSpecResolver.resolveCap("Y", ButtonGlyphStyle.XBOX)
        assertEquals(0xFF272B33, xboxA.capTopColorHex)
        assertEquals(0xFF4ADE80, xboxA.contentColorHex)
        assertEquals(0xFFF87171, xboxB.contentColorHex)
        assertEquals(0xFF60A5FA, xboxX.contentColorHex)
        assertEquals(0xFFFACC15, xboxY.contentColorHex)
        assertEquals(PhysicalGlyphShape.XBOX_VIEW, ControllerGlyphSpecResolver.resolveCap("SELECT", ButtonGlyphStyle.XBOX).shape)
        assertEquals(PhysicalGlyphShape.XBOX_MENU, ControllerGlyphSpecResolver.resolveCap("START", ButtonGlyphStyle.XBOX).shape)
        assertEquals(GlyphVectorIcon.XBOX_VIEW_WINDOWS, ControllerGlyphSpecResolver.resolveCap("SELECT", ButtonGlyphStyle.XBOX).vectorIcon)
        assertEquals(GlyphVectorIcon.XBOX_MENU_LINES, ControllerGlyphSpecResolver.resolveCap("START", ButtonGlyphStyle.XBOX).vectorIcon)

        // Sega Dreamcast button glyphs removed (4 styles total: AYN, NINTENDO, PLAYSTATION, XBOX)
        assertEquals(4, ButtonGlyphStyle.entries.size)
    }

    @Test
    fun changelogPostUpdateDigestParsesRealChangelogFile() {
        val changelogFile = listOf(File("../CHANGELOG.md"), File("CHANGELOG.md"))
            .firstOrNull { it.exists() && it.isFile }
        assertNotNull("Expected CHANGELOG.md to exist in repository root", changelogFile)
        val markdown = changelogFile!!.readText(Charsets.UTF_8)

        val digest = ChangelogParser.buildSummaryDigest(
            markdown = markdown,
            currentVersionName = "0.1.0-alpha.34",
            previousVersionName = "0.1.0-alpha.33",
            isPostUpdate = true
        )
        assertNotNull("Expected non-null post-update digest for alpha.33 -> alpha.34", digest)
        assertEquals("v0.1.0-alpha.34", digest!!.currentVersionTag)
        assertEquals("v0.1.0-alpha.33", digest.previousVersionTag)
        assertTrue(digest.isPostUpdate)
        assertTrue("Expected highlights for alpha.34", digest.highlights.isNotEmpty())
        assertTrue("Expected allEntries for alpha.34", digest.allEntries.isNotEmpty())
    }

    @Test
    fun desaturateColorMatchesExpectedSaturationEndpoints() {
        val source = Color(red = 0.8f, green = 0.2f, blue = 0.4f, alpha = 0.75f)

        val mono = desaturateColor(source, 0f)
        assertEquals(mono.red, mono.green, 0.005f)
        assertEquals(mono.green, mono.blue, 0.005f)
        assertEquals(source.alpha, mono.alpha, 0.005f)

        val mid = desaturateColor(source, 0.5f)
        val expectedLum = 0.2126f * source.red + 0.7152f * source.green + 0.0722f * source.blue
        assertEquals(expectedLum + (source.red - expectedLum) * 0.5f, mid.red, 0.005f)
        assertEquals(expectedLum + (source.green - expectedLum) * 0.5f, mid.green, 0.005f)
        assertEquals(expectedLum + (source.blue - expectedLum) * 0.5f, mid.blue, 0.005f)
        assertEquals(source.alpha, mid.alpha, 0.005f)

        val full = desaturateColor(source, 1f)
        assertEquals(source.red, full.red, 0.005f)
        assertEquals(source.green, full.green, 0.005f)
        assertEquals(source.blue, full.blue, 0.005f)
        assertEquals(source.alpha, full.alpha, 0.005f)
    }

    @Test
    fun localOnlyFilterAndPreviewCoverOrderingExcludeCloudHiddenAndSortArticles() {
        val snes = ConsoleInfo(
            id = "snes",
            name = "Super Nintendo",
            shortName = "SNES",
            releaseYear = 1990,
            manufacturer = "Nintendo",
            bio = "16-bit"
        )
        val gba = ConsoleInfo(
            id = "gba",
            name = "Game Boy Advance",
            shortName = "GBA",
            releaseYear = 2001,
            manufacturer = "Nintendo",
            bio = "Handheld"
        )
        val games = listOf(
            GameItem(
                id = "s1",
                consoleId = "snes",
                title = "The Legend of Zelda",
                romUri = "file:///roms/snes/zelda.sfc",
                boxArtUrl = "file:///art/zelda.png",
                isFavorite = true,
                lastPlayedEpochMs = 5000L,
                storageSource = GameStorageSource.INTERNAL
            ),
            GameItem(
                id = "s2",
                consoleId = "snes",
                title = "Chrono Trigger",
                romUri = "file:///roms/snes/chrono.sfc",
                boxArtUrl = "file:///art/chrono.png",
                lastPlayedEpochMs = 3000L,
                storageSource = GameStorageSource.INTERNAL
            ),
            GameItem(
                id = "s_hidden",
                consoleId = "snes",
                title = "Aardvark Hidden",
                romUri = "file:///roms/snes/hidden.sfc",
                boxArtUrl = "file:///art/hidden.png",
                isHidden = true,
                storageSource = GameStorageSource.INTERNAL
            ),
            GameItem(
                id = "s_noart",
                consoleId = "snes",
                title = "Alpha No Art",
                romUri = "file:///roms/snes/alpha.sfc",
                boxArtUrl = "  ",
                storageSource = GameStorageSource.INTERNAL
            ),
            GameItem(
                id = "g1",
                consoleId = "gba",
                title = "Advance Wars",
                romUri = "file:///roms/gba/aw.gba",
                boxArtUrl = "file:///art/aw.png",
                isFavorite = true,
                lastPlayedEpochMs = 4000L,
                storageSource = GameStorageSource.SECONDARY
            ),
            GameItem(
                id = "cloud_uri",
                consoleId = "snes",
                title = "Cloud Rom By Uri",
                romUri = "romm://99/cloud.sfc",
                boxArtUrl = "https://romm.local/cover.png",
                storageSource = GameStorageSource.INTERNAL
            ),
            GameItem(
                id = "cloud_src",
                consoleId = "gba",
                title = "Cloud Rom By Source",
                romUri = null,
                boxArtUrl = "https://romm.local/cover2.png",
                storageSource = GameStorageSource.CLOUD
            )
        )

        val (localConsoles, localGames) = LibraryQueryEngine.filterLocalLibrary(
            consoles = listOf(snes, gba),
            games = games,
            catalogConsolesById = mapOf("snes" to snes, "gba" to gba)
        )
        assertEquals(2, localConsoles.size)
        assertEquals(4, localConsoles.first { it.id == "snes" }.gameCount)
        assertEquals(1, localConsoles.first { it.id == "gba" }.gameCount)
        assertFalse(localGames.any { it.id == "cloud_uri" || it.id == "cloud_src" })

        val collection = GameCollection(
            id = "col_fav",
            name = "My Picks",
            isPinnedToHome = true,
            createdAtEpochMs = 1L,
            itemKeys = listOf("game:s1", "game:g1", "game:s_hidden")
        )
        val deckItems = listOf(
            LibraryDeckItem.BuiltInFolder(BuiltInLibraryFolderKind.ALL, gameCount = localGames.size),
            LibraryDeckItem.BuiltInFolder(BuiltInLibraryFolderKind.FAVOURITES, gameCount = 2),
            LibraryDeckItem.BuiltInFolder(BuiltInLibraryFolderKind.RECENT, gameCount = 3),
            LibraryDeckItem.CustomCollectionFolder(collection, gameCount = 2),
            LibraryDeckItem.ConsoleDeck(snes),
            LibraryDeckItem.ConsoleDeck(gba)
        )

        val previews = LibraryPreviewCoverHelper.buildPreviewCoverUrls(
            deckItems = deckItems,
            games = localGames,
            limitPerDeck = 20
        )

        // Leading "The " is ignored by AlphabetIndex.sortTitleKey -> Advance Wars, Chrono Trigger, The Legend of Zelda
        assertEquals(
            listOf("file:///art/aw.png", "file:///art/chrono.png", "file:///art/zelda.png"),
            previews["builtin:${BuiltInLibraryFolderKind.ALL.smartType.id}"]
        )
        assertEquals(
            listOf("file:///art/aw.png", "file:///art/zelda.png"),
            previews["builtin:${BuiltInLibraryFolderKind.FAVOURITES.smartType.id}"]
        )
        assertEquals(
            listOf("file:///art/aw.png", "file:///art/chrono.png", "file:///art/zelda.png"),
            previews["builtin:${BuiltInLibraryFolderKind.RECENT.smartType.id}"]
        )
        assertEquals(
            listOf("file:///art/aw.png", "file:///art/zelda.png"),
            previews["collection:col_fav"]
        )
        assertEquals(
            listOf("file:///art/chrono.png", "file:///art/zelda.png"),
            previews["console:snes"]
        )
        assertEquals(
            listOf("file:///art/aw.png"),
            previews["console:gba"]
        )

        val limited = LibraryPreviewCoverHelper.buildPreviewCoverUrls(
            deckItems = listOf(LibraryDeckItem.BuiltInFolder(BuiltInLibraryFolderKind.ALL, gameCount = 3)),
            games = localGames,
            limitPerDeck = 2
        )
        assertEquals(
            listOf("file:///art/aw.png", "file:///art/chrono.png"),
            limited["builtin:${BuiltInLibraryFolderKind.ALL.smartType.id}"]
        )
    }
}
