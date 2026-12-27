package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.system.BackupPreferencesSnapshot
import com.kvn92.androidfrontend.core.system.LauncherBackupCodec
import com.kvn92.androidfrontend.core.system.LauncherBackupPayload
import com.kvn92.androidfrontend.data.model.AnimatedBackgroundStyle
import com.kvn92.androidfrontend.data.model.ButtonGlyphStyle
import com.kvn92.androidfrontend.data.model.RommAuthMode
import com.kvn92.androidfrontend.data.remote.RommAuthHelper
import com.kvn92.androidfrontend.ui.components.CoverFlowDeckMath
import com.kvn92.androidfrontend.viewmodel.RommLoginNavigator
import com.kvn92.androidfrontend.viewmodel.RommLoginSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
        assertEquals(5, ButtonGlyphStyle.entries.size)
        assertEquals(ButtonGlyphStyle.AYN, ButtonGlyphStyle.entries.first())

        assertEquals(10, AnimatedBackgroundStyle.entries.size)
        assertEquals(AnimatedBackgroundStyle.THEME_DEFAULT, AnimatedBackgroundStyle.entries.first())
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
            animatedBackground = AnimatedBackgroundStyle.AURORA_CURTAINS.name,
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
        assertEquals(AnimatedBackgroundStyle.AURORA_CURTAINS.name, decoded.preferences.animatedBackground)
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

        // Concave curved 3D tilt symmetry and sign convention (left +28..+34°, center = 0°, right -28..-34°)
        assertEquals(0f, CoverFlowDeckMath.rotationYDegrees(0f), 0.001f)
        assertEquals(28f, CoverFlowDeckMath.rotationYDegrees(-1f), 0.001f)
        assertEquals(34f, CoverFlowDeckMath.rotationYDegrees(-5f), 0.001f)
        assertEquals(-28f, CoverFlowDeckMath.rotationYDegrees(1f), 0.001f)
        assertEquals(
            -CoverFlowDeckMath.rotationYDegrees(2.5f),
            CoverFlowDeckMath.rotationYDegrees(-2.5f),
            0.001f
        )
        assertEquals(0f, CoverFlowDeckMath.rotationYDegrees(-2f, reduceMotion = true), 0.001f)
        assertEquals(0f, CoverFlowDeckMath.rotationYDegrees(2f, reduceMotion = true), 0.001f)

        // Strong hero scale contrast: 1.22x center, 0.78x neighbor, 0.64x outer wing
        assertEquals(1.22f, CoverFlowDeckMath.scale(0f), 0.001f)
        assertEquals(0.78f, CoverFlowDeckMath.scale(1f), 0.001f)
        assertEquals(0.64f, CoverFlowDeckMath.scale(5f), 0.001f)
        assertTrue(CoverFlowDeckMath.scale(0f) > CoverFlowDeckMath.scale(1f))
        assertTrue(CoverFlowDeckMath.scale(1f) > CoverFlowDeckMath.scale(2f))
        assertTrue(CoverFlowDeckMath.scale(2f) > CoverFlowDeckMath.scale(4f))

        // Slight-overlap edge-to-edge horizontal translation is 0 at center, strictly increasing, and matches 1:1 drag step
        val containerW = 800f
        val cardW = 180f
        assertEquals(0f, CoverFlowDeckMath.translationXPx(0f, containerW, cardW), 0.001f)
        val positions = (-6..6).map { CoverFlowDeckMath.translationXPx(it.toFloat(), containerW, cardW) }
        for (i in 0 until positions.lastIndex) {
            assertTrue("translationX must be strictly increasing", positions[i] < positions[i + 1])
        }
        assertTrue(
            "Expected wing to stretch toward screen edge",
            CoverFlowDeckMath.translationXPx(5f, containerW, cardW) > 360f
        )
        assertEquals(
            CoverFlowDeckMath.translationXPx(1f, containerW, cardW),
            CoverFlowDeckMath.dragPixelsPerCard(containerW, cardW),
            0.001f
        )

        // Window clamping (center ±6 max)
        assertEquals(IntRange.EMPTY, CoverFlowDeckMath.visibleIndexRange(0, 0))
        assertEquals(0..6, CoverFlowDeckMath.visibleIndexRange(0, 20))
        assertEquals(4..16, CoverFlowDeckMath.visibleIndexRange(10, 20))
        assertEquals(13..19, CoverFlowDeckMath.visibleIndexRange(19, 20))

        // 100% opaque cards + progressive black dimming scrim (0 -> 0.78)
        assertEquals(1f, CoverFlowDeckMath.layerAlpha(0f), 0.001f)
        assertEquals(1f, CoverFlowDeckMath.layerAlpha(2f), 0.001f)
        assertEquals(1f, CoverFlowDeckMath.layerAlpha(6f), 0.001f)
        assertEquals(0f, CoverFlowDeckMath.dimScrimAlpha(0f), 0.001f)
        assertEquals(0.28f, CoverFlowDeckMath.dimScrimAlpha(1f), 0.001f)
        assertEquals(0.52f, CoverFlowDeckMath.dimScrimAlpha(2f), 0.001f)
        assertEquals(0.68f, CoverFlowDeckMath.dimScrimAlpha(3f), 0.001f)
        assertEquals(0.78f, CoverFlowDeckMath.dimScrimAlpha(6f), 0.001f)

        // Zoomed-in side cards (1.55x) smoothly zooming out to full view (1.0x) at center
        assertEquals(1.0f, CoverFlowDeckMath.artworkZoomScale(0f), 0.001f)
        assertEquals(1.55f, CoverFlowDeckMath.artworkZoomScale(-1f), 0.001f)
        assertEquals(1.55f, CoverFlowDeckMath.artworkZoomScale(2f), 0.001f)
        assertTrue(CoverFlowDeckMath.artworkZoomScale(0.5f) in 1.2f..1.35f)
        assertEquals(1.0f, CoverFlowDeckMath.artworkZoomScale(2f, reduceMotion = true), 0.001f)

        // Inner shadow-box parallax & thick 3D box side-wall thickness
        assertEquals(0f, CoverFlowDeckMath.artworkParallaxPx(0f, cardW), 0.001f)
        assertTrue(CoverFlowDeckMath.artworkParallaxPx(1f, cardW) > 0f)
        assertEquals(
            -CoverFlowDeckMath.artworkParallaxPx(1f, cardW),
            CoverFlowDeckMath.artworkParallaxPx(-1f, cardW),
            0.001f
        )
        assertEquals(0f, CoverFlowDeckMath.artworkParallaxPx(1f, cardW, reduceMotion = true), 0.001f)

        assertEquals(0f, CoverFlowDeckMath.slabEdgeThicknessPx(0f, 12f), 0.001f)
        assertEquals(9.36f, CoverFlowDeckMath.slabEdgeThicknessPx(1f, 12f), 0.001f)
        assertEquals(12f, CoverFlowDeckMath.slabEdgeThicknessPx(-2f, 12f), 0.001f)
        assertEquals(0f, CoverFlowDeckMath.slabEdgeThicknessPx(1f, 12f, reduceMotion = true), 0.001f)

        // zIndex equals -abs(index - center), peaking at 0f and descending outward
        assertEquals(0f, CoverFlowDeckMath.zIndexFor(5, 5), 0.001f)
        assertEquals(-1f, CoverFlowDeckMath.zIndexFor(4, 5), 0.001f)
        assertEquals(-3f, CoverFlowDeckMath.zIndexFor(2, 5), 0.001f)
        assertEquals(CoverFlowDeckMath.zIndexFor(3, 5), CoverFlowDeckMath.zIndexFor(7, 5), 0.001f)
    }
}
