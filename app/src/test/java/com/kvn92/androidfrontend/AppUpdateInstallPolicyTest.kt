package com.kvn92.androidfrontend

import android.content.pm.PackageInstaller
import com.kvn92.androidfrontend.core.system.AppUpdateInstallPolicy
import org.junit.Assert.assertEquals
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
}
