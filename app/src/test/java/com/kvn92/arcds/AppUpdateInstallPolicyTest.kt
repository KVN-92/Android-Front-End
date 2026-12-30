package com.kvn92.arcds

import android.content.pm.PackageInstaller
import com.kvn92.arcds.core.system.AllFilesAccessFallbackPolicy
import com.kvn92.arcds.core.system.AllFilesSettingsStep
import com.kvn92.arcds.core.system.AppUpdateInstallPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateInstallPolicyTest {

    @Test
    fun `installer status classification distinguishes user prompt success abort and failure`() {
        assertEquals(
            AppUpdateInstallPolicy.InstallerOutcome.PENDING_USER_ACTION,
            AppUpdateInstallPolicy.classifyInstallerStatus(PackageInstaller.STATUS_PENDING_USER_ACTION)
        )
        assertEquals(
            AppUpdateInstallPolicy.InstallerOutcome.SUCCESS,
            AppUpdateInstallPolicy.classifyInstallerStatus(PackageInstaller.STATUS_SUCCESS)
        )
        assertEquals(
            AppUpdateInstallPolicy.InstallerOutcome.USER_ABORTED,
            AppUpdateInstallPolicy.classifyInstallerStatus(PackageInstaller.STATUS_FAILURE_ABORTED)
        )
        assertEquals(
            AppUpdateInstallPolicy.InstallerOutcome.FAILURE,
            AppUpdateInstallPolicy.classifyInstallerStatus(PackageInstaller.STATUS_FAILURE_CONFLICT)
        )
        assertEquals(
            AppUpdateInstallPolicy.InstallerOutcome.FAILURE,
            AppUpdateInstallPolicy.classifyInstallerStatus(PackageInstaller.STATUS_FAILURE_INVALID)
        )
    }

    @Test
    fun `single-popup update policy disables extra notifications and Shizuku silent self-update`() {
        assertFalse(AppUpdateInstallPolicy.POST_UPDATE_NOTIFICATIONS)
        assertFalse(AppUpdateInstallPolicy.ALLOW_SHIZUKU_SILENT_SELF_UPDATE)
    }

    @Test
    fun `update notification copy includes clean version and Update App or Open App guidance`() {
        val (readyTitle, readyBody) = AppUpdateInstallPolicy.formatUpdateReadyCopy("v0.1.0-alpha.50")
        assertEquals("Update Ready (v0.1.0-alpha.50)", readyTitle)
        assertTrue(readyBody.contains("Update App"))

        val (doneTitle, doneBody) = AppUpdateInstallPolicy.formatUpdateCompleteCopy("0.1.0-alpha.50")
        assertEquals("ArcDS Updated", doneTitle)
        assertTrue(doneBody.contains("Open App"))
        assertTrue(doneBody.contains("v0.1.0-alpha.50"))

        val (permTitle, permBody) = AppUpdateInstallPolicy.formatPermissionNeededCopy("v0.1.0-alpha.50")
        assertTrue(permTitle.contains("v0.1.0-alpha.50"))
        assertTrue(permBody.contains("Install unknown apps"))
    }

    @Test
    fun `all files access fallback steps from per-app to general list to app info on instant bounce`() {
        assertEquals(
            listOf(
                AllFilesSettingsStep.PER_APP_ALL_FILES,
                AllFilesSettingsStep.GENERAL_ALL_FILES,
                AllFilesSettingsStep.APP_INFO
            ),
            AllFilesAccessFallbackPolicy.stepsForSdk(34)
        )
        assertEquals(
            listOf(AllFilesSettingsStep.APP_INFO),
            AllFilesAccessFallbackPolicy.stepsForSdk(29)
        )

        // Instant bounce (< 900ms) while ungranted steps forward to general list, then App Info, then stops
        assertEquals(
            AllFilesSettingsStep.GENERAL_ALL_FILES,
            AllFilesAccessFallbackPolicy.nextStepAfterReturn(
                currentStep = AllFilesSettingsStep.PER_APP_ALL_FILES,
                sdkInt = 34,
                elapsedMs = 220L,
                hasAllFilesAccess = false
            )
        )
        assertEquals(
            AllFilesSettingsStep.APP_INFO,
            AllFilesAccessFallbackPolicy.nextStepAfterReturn(
                currentStep = AllFilesSettingsStep.GENERAL_ALL_FILES,
                sdkInt = 34,
                elapsedMs = 180L,
                hasAllFilesAccess = false
            )
        )
        assertNull(
            AllFilesAccessFallbackPolicy.nextStepAfterReturn(
                currentStep = AllFilesSettingsStep.APP_INFO,
                sdkInt = 34,
                elapsedMs = 150L,
                hasAllFilesAccess = false
            )
        )

        // Normal user stay (>= 900ms) or granted return never triggers fallback
        assertNull(
            AllFilesAccessFallbackPolicy.nextStepAfterReturn(
                currentStep = AllFilesSettingsStep.PER_APP_ALL_FILES,
                sdkInt = 34,
                elapsedMs = 1500L,
                hasAllFilesAccess = false
            )
        )
        assertNull(
            AllFilesAccessFallbackPolicy.nextStepAfterReturn(
                currentStep = AllFilesSettingsStep.PER_APP_ALL_FILES,
                sdkInt = 34,
                elapsedMs = 200L,
                hasAllFilesAccess = true
            )
        )
    }
}
