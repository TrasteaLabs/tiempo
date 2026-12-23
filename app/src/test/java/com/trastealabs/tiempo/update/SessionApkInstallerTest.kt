package com.trastealabs.tiempo.update

import android.app.Application
import android.content.pm.PackageInstaller
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** 029 (F16): cada toque en «Instalar» quita la copia del anterior, y el aviso de esa no cuenta como de la nueva. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SessionApkInstallerTest {
    @get:Rule val tmp = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Application>()

    @Test fun `la segunda instalacion quita la primera y solo cuentan los avisos de la segunda`() {
        shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
        val apk = tmp.newFile("tiempo.apk").apply { writeBytes(ByteArray(64)) }
        val installer = SessionApkInstaller(context)
        val sessions: PackageInstaller = context.packageManager.packageInstaller

        assertEquals(InstallStart.STARTED, installer.install(apk))
        val first = sessions.mySessions.single().sessionId
        assertTrue(SessionApkInstaller.isCurrent(first))

        assertEquals(InstallStart.STARTED, installer.install(apk))
        val second = sessions.mySessions.single().sessionId
        assertFalse(SessionApkInstaller.isCurrent(first))
        assertTrue(SessionApkInstaller.isCurrent(second))
    }
}
