package com.kvn92.arcds

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import coil.size.Size
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.data.model.RommAuthMode
import com.kvn92.arcds.ui.components.AlphaTrimAndOutlineTransformation
import com.kvn92.arcds.ui.components.ConsoleControllerKeyboardPanel
import com.kvn92.arcds.ui.components.GameLogoSmartTrimAndOutlineTransformation
import com.kvn92.arcds.ui.components.LocalConsoleKeyboard
import com.kvn92.arcds.ui.components.LocalIsDualScreenMode
import com.kvn92.arcds.ui.components.LocalIsTouchOnlyMode
import com.kvn92.arcds.ui.components.LogoMicroOutlineMath
import com.kvn92.arcds.ui.screens.RommConfigFullScreenPage
import com.kvn92.arcds.ui.theme.ArcDsTheme
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import com.kvn92.arcds.viewmodel.ConsoleKeyboardController
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(
    application = android.app.Application::class,
    sdk = [34],
    qualifiers = "w1280dp-h720dp-mdpi"
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Alpha87LogoMicroOutlinesAndRommLoginFixesTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun microOutlineRadiusStaysSubPixelAndCacheKeysAreBumped() {
        for (h in listOf(24, 40, 80, 160, 240, 400)) {
            val r = LogoMicroOutlineMath.computeRadiusPx(h)
            assertTrue("Expected radius in [0.48, 0.82] for h=$h, got $r", r in 0.48f..0.82f)
            assertTrue("Radius must stay strictly < 1.0px, got $r", r < 1.0f)
        }
        val consoleTransform = AlphaTrimAndOutlineTransformation(
            outlineColorArgb = LogoMicroOutlineMath.DARK_SURFACE_WHITE_OUTLINE_ARGB
        )
        assertTrue(consoleTransform.cacheKey.contains("v4"))
        val gameTransform = GameLogoSmartTrimAndOutlineTransformation(isLightSurface = false)
        assertTrue(gameTransform.cacheKey.contains("v2"))
    }

    @Test
    fun consoleAndGameMicroOutlinesAreSubtleAt1pxAndZeroAt2px() = runBlocking {
        // Synthetic logo: 120x80 transparent canvas with a solid 40x30 red-ish rect centered inside.
        val src = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(src)
        val paint = Paint().apply {
            color = Color.rgb(210, 40, 40)
            style = Paint.Style.FILL
            isAntiAlias = false
        }
        canvas.drawRect(40f, 25f, 80f, 55f, paint)

        val consoleOut = AlphaTrimAndOutlineTransformation(
            outlineColorArgb = LogoMicroOutlineMath.DARK_SURFACE_WHITE_OUTLINE_ARGB
        ).transform(src, Size.ORIGINAL)
        val gameOut = GameLogoSmartTrimAndOutlineTransformation(
            isLightSurface = false
        ).transform(src, Size.ORIGINAL)

        verifyMicroOutlinePixels("consoleLogo", consoleOut, expectedMaxAlphaAt1px = 175)
        verifyMicroOutlinePixels("gameLogo", gameOut, expectedMaxAlphaAt1px = 175)

        consoleOut.recycle()
        gameOut.recycle()
        src.recycle()
    }

    private fun verifyMicroOutlinePixels(
        label: String,
        bmp: Bitmap,
        expectedMaxAlphaAt1px: Int
    ) {
        // Locate bounding box of opaque foreground pixels (alpha == 255)
        var minX = bmp.width
        var maxX = -1
        var minY = bmp.height
        var maxY = -1
        for (y in 0 until bmp.height) {
            for (x in 0 until bmp.width) {
                val a = Color.alpha(bmp.getPixel(x, y))
                if (a >= 250) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        assertTrue("$label must retain opaque core", maxX > minX && maxY > minY)
        val midY = (minY + maxY) / 2
        val midX = (minX + maxX) / 2

        val alpha1pxLeft = Color.alpha(bmp.getPixel(minX - 1, midY))
        val alpha1pxTop = Color.alpha(bmp.getPixel(midX, minY - 1))
        assertTrue("$label 1px left edge should have subtle outline, got $alpha1pxLeft", alpha1pxLeft in 1..expectedMaxAlphaAt1px)
        assertTrue("$label 1px top edge should have subtle outline, got $alpha1pxTop", alpha1pxTop in 1..expectedMaxAlphaAt1px)

        // At >= 2px from every straight glyph edge, outline alpha must be strictly 0.
        if (minX - 2 >= 0) {
            assertEquals("$label 2px left must be transparent", 0, Color.alpha(bmp.getPixel(minX - 2, midY)))
        }
        if (maxX + 2 < bmp.width) {
            assertEquals("$label 2px right must be transparent", 0, Color.alpha(bmp.getPixel(maxX + 2, midY)))
        }
        if (minY - 2 >= 0) {
            assertEquals("$label 2px top must be transparent", 0, Color.alpha(bmp.getPixel(midX, minY - 2)))
        }
        if (maxY + 2 < bmp.height) {
            assertEquals("$label 2px bottom must be transparent", 0, Color.alpha(bmp.getPixel(midX, maxY + 2)))
        }
    }

    @Test
    fun companionFocusabilityAndNativeImeControllerHandoffWork() {
        assertTrue(CompanionFocusabilityPolicy.shouldSetNotFocusableFlag(isLauncherInForeground = false, isConsoleKeyboardOpen = false))
        assertFalse(CompanionFocusabilityPolicy.shouldSetNotFocusableFlag(isLauncherInForeground = true, isConsoleKeyboardOpen = true))
        assertFalse(CompanionFocusabilityPolicy.shouldSetNotFocusableFlag(isLauncherInForeground = true, isConsoleKeyboardOpen = false))

        val kb = ConsoleKeyboardController()
        var closedCount = 0
        var swappedCount = 0
        kb.registerNativeImeSession(
            fieldId = "romm_url",
            onCloseNativeIme = {
                closedCount += 1
                kb.unregisterNativeImeSession("romm_url")
            },
            onSwapToConsoleKeyboard = {
                swappedCount += 1
            }
        )
        assertTrue(kb.isNativeImeOpen.value)
        // Direction or Confirm swaps seamlessly into Console Controller Keyboard.
        assertTrue(kb.handleCommand(ControllerCommand.MOVE_DOWN))
        assertEquals(1, swappedCount)
        assertEquals(0, closedCount)
        assertTrue(kb.handleCommand(ControllerCommand.CONFIRM))
        assertEquals(2, swappedCount)

        // BACK closes native IME session without letting back escape to dismiss the login form.
        assertTrue(kb.handleCommand(ControllerCommand.BACK))
        assertEquals(1, closedCount)
        assertFalse(kb.isNativeImeOpen.value)

        // Subsequent HOME passes through after closing native IME if active again.
        kb.registerNativeImeSession(
            fieldId = "romm_user",
            onCloseNativeIme = {
                closedCount += 1
                kb.unregisterNativeImeSession("romm_user")
            },
            onSwapToConsoleKeyboard = { swappedCount += 1 }
        )
        assertFalse(kb.handleCommand(ControllerCommand.HOME))
        assertEquals(2, closedCount)
        assertFalse(kb.isNativeImeOpen.value)
    }

    @Test
    fun rommLoginHybridModeKeyboardBackAndFieldSwitchNeverCrashOrDismiss() {
        val kb = ConsoleKeyboardController()
        val commands = MutableSharedFlow<ControllerCommand>(extraBufferCapacity = 16)
        var dismissed = false

        composeRule.setContent {
            val kbState by kb.state.collectAsState()
            ArcDsTheme {
                CompositionLocalProvider(
                    LocalPlatformStyle provides ConsolePlatformPalette.forHub(com.kvn92.arcds.data.model.LauncherHub.ROMM),
                    LocalConsoleKeyboard provides kb,
                    LocalIsTouchOnlyMode provides false,
                    LocalIsDualScreenMode provides false
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        RommConfigFullScreenPage(
                            initialUrl = "",
                            initialUsername = "",
                            initialPassword = "",
                            initialToken = "",
                            initialAuthMode = RommAuthMode.ACCOUNT,
                            subPageCommands = commands,
                            onSave = { _, _, _, _, _ -> },
                            onDismiss = { dismissed = true }
                        )
                        if (kbState.isOpen) {
                            ConsoleControllerKeyboardPanel(
                                state = kbState,
                                controller = kb,
                                accentColor = ConsolePlatformPalette.forHub(com.kvn92.arcds.data.model.LauncherHub.ROMM).primaryAccent
                            )
                        }
                    }
                }
            }
        }

        // Tap Server URL -> Hybrid Mode opens Console Keyboard.
        composeRule.onNodeWithTag("settings_romm_server_url_field").performClick()
        settle()
        assertTrue("Expected ConsoleKeyboard to open on tap in Hybrid Mode", kb.state.value.isOpen)
        kb.handleCommand(ControllerCommand.MOVE_RIGHT)
        kb.handleCommand(ControllerCommand.CONFIRM)
        assertTrue(kb.state.value.text.isNotEmpty())

        // Back out of keyboard — must NOT dismiss RomM login page.
        assertTrue(kb.handleCommand(ControllerCommand.BACK))
        settle()
        assertFalse(kb.state.value.isOpen)
        assertFalse("Backing out of keyboard must not dismiss RomM login", dismissed)

        // Tap Username, back out, then Password, back out — zero crashes.
        composeRule.onNodeWithTag("settings_romm_username_field").performClick()
        settle()
        assertTrue(kb.state.value.isOpen)
        assertTrue(kb.handleCommand(ControllerCommand.BACK))
        settle()
        assertFalse(kb.state.value.isOpen)

        composeRule.onNodeWithTag("settings_romm_secret_field").performClick()
        settle()
        assertTrue(kb.state.value.isOpen)
        assertTrue(kb.handleCommand(ControllerCommand.BACK))
        settle()
        assertFalse(kb.state.value.isOpen)
        assertFalse(dismissed)
    }

    @Test
    fun rommLoginNativeImeTouchOnlyRapidFieldSwitchingNeverCrashes() {
        val kb = ConsoleKeyboardController()
        val commands = MutableSharedFlow<ControllerCommand>(extraBufferCapacity = 16)
        var dismissed = false

        composeRule.setContent {
            ArcDsTheme {
                CompositionLocalProvider(
                    LocalPlatformStyle provides ConsolePlatformPalette.forHub(com.kvn92.arcds.data.model.LauncherHub.ROMM),
                    LocalConsoleKeyboard provides kb,
                    LocalIsTouchOnlyMode provides true,
                    LocalIsDualScreenMode provides false
                ) {
                    RommConfigFullScreenPage(
                        initialUrl = "http://192.168.1.50:8080",
                        initialUsername = "admin",
                        initialPassword = "",
                        initialToken = "",
                        initialAuthMode = RommAuthMode.ACCOUNT,
                        subPageCommands = commands,
                        onSave = { _, _, _, _, _ -> },
                        onDismiss = { dismissed = true }
                    )
                }
            }
        }

        // Exact crash reproducer: focus box 1 -> back out -> press box 2 -> switch to box 3 -> back to box 1.
        composeRule.onNodeWithTag("settings_romm_server_url_field").performClick()
        settle()
        assertTrue("Expected native IME session active", kb.isNativeImeOpen.value)

        // Back out cleanly via BACK.
        assertTrue(kb.handleCommand(ControllerCommand.BACK))
        settle()
        assertFalse(kb.isNativeImeOpen.value)
        assertFalse(dismissed)

        // Tap box 2 (Username).
        composeRule.onNodeWithTag("settings_romm_username_field").performClick()
        settle()
        assertTrue(kb.isNativeImeOpen.value)

        // Direct switch to box 3 (Password) while box 2 is focused — tests deferred post-frame teardown!
        composeRule.onNodeWithTag("settings_romm_secret_field").performClick()
        settle()
        assertTrue(kb.isNativeImeOpen.value)

        // Direct switch back to box 1 (Server URL).
        composeRule.onNodeWithTag("settings_romm_server_url_field").performClick()
        settle()
        assertTrue(kb.isNativeImeOpen.value)

        // Final BACK unwind closes IME cleanly without dismissing RomM login.
        assertTrue(kb.handleCommand(ControllerCommand.BACK))
        settle()
        assertFalse(kb.isNativeImeOpen.value)
        assertFalse(dismissed)
    }

    private fun settle() {
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()
        composeRule.mainClock.advanceTimeBy(32L)
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(32L)
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }
}
