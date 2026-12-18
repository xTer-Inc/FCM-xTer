package com.xter.fcmxter

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.xter.fcmxter.cloud.AccessGateStatus
import com.xter.fcmxter.cloud.ProtectionFreezeManager
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.receiver.BootAndProtectionReceiver
import com.xter.fcmxter.receiver.ScreenReceiver
import com.xter.fcmxter.service.FcmKeepAliveService
import com.xter.fcmxter.setedit.SetEditRepository
import com.xter.fcmxter.setedit.SetEditSettingsHelper
import com.xter.fcmxter.setedit.SettingTable
import com.xter.fcmxter.system.SystemProtectionHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = FcmXterApplication::class)
class AccessFreezeRobolectricTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        runCatching {
            WorkManager.initialize(
                context,
                Configuration.Builder().build()
            )
        }
        PreferencesRepository.setAccessBlockStateSync(context, isBlocked = false, blockStatus = "")
        PreferencesRepository.setKeepAliveEnabledSync(context, false)
    }

    @Test
    fun `persisted access block state maps banned deleted pending and approved accurately`() {
        assertFalse(PreferencesRepository.isAccessBlockedSync(context))
        assertEquals(AccessGateStatus.APPROVED, PreferencesRepository.persistedAccessGateStatus(context))

        PreferencesRepository.setAccessBlockStateSync(context, isBlocked = true, blockStatus = "banned")
        assertTrue(PreferencesRepository.isAccessBlockedSync(context))
        assertEquals("banned", PreferencesRepository.getAccessBlockStatusSync(context))
        assertEquals(AccessGateStatus.BANNED, PreferencesRepository.persistedAccessGateStatus(context))

        PreferencesRepository.setAccessBlockStateSync(context, isBlocked = true, blockStatus = "deleted")
        assertTrue(PreferencesRepository.isAccessBlockedSync(context))
        assertEquals("deleted", PreferencesRepository.getAccessBlockStatusSync(context))
        assertEquals(AccessGateStatus.DELETED, PreferencesRepository.persistedAccessGateStatus(context))

        PreferencesRepository.setAccessBlockStateSync(context, isBlocked = true, blockStatus = "pending_approval")
        assertTrue(PreferencesRepository.isAccessBlockedSync(context))
        assertEquals("pending_approval", PreferencesRepository.getAccessBlockStatusSync(context))
        assertEquals(AccessGateStatus.PENDING_APPROVAL, PreferencesRepository.persistedAccessGateStatus(context))

        PreferencesRepository.setAccessBlockStateSync(context, isBlocked = false, blockStatus = "")
        assertFalse(PreferencesRepository.isAccessBlockedSync(context))
        assertEquals("", PreferencesRepository.getAccessBlockStatusSync(context))
        assertEquals(AccessGateStatus.APPROVED, PreferencesRepository.persistedAccessGateStatus(context))
    }

    @Test
    fun `freezeAll disables keepAlive and blocks writes wake and receivers when blocked`() {
        PreferencesRepository.setKeepAliveEnabledSync(context, true)
        assertTrue(PreferencesRepository.isKeepAliveEnabledSync(context))

        PreferencesRepository.setAccessBlockStateSync(context, isBlocked = true, blockStatus = "banned")
        ProtectionFreezeManager.freezeAll(context)

        assertFalse(PreferencesRepository.isKeepAliveEnabledSync(context))
        assertFalse(FcmKeepAliveService.isRunning)

        val milletRes = SetEditSettingsHelper.writeMilletWhitelist(context, setOf("com.zing.zalo"))
        assertFalse(milletRes.writeAttempted)
        assertFalse(milletRes.writeSucceeded)

        assertFalse(SetEditSettingsHelper.putSystemSettingDirect(context, "screen_off_timeout", "60000"))
        assertFalse(SetEditSettingsHelper.runShizukuImmediateWake(context))
        assertFalse(SetEditRepository.putSetting(context, SettingTable.SYSTEM, "screen_off_timeout", "60000"))
        assertFalse(SetEditRepository.deleteSetting(context, SettingTable.SYSTEM, "screen_off_timeout"))

        assertEquals(0, SystemProtectionHelper.wakeFcmNow(context))
        val (toggleOk, nextSel) = SystemProtectionHelper.togglePackageInMillet(context, "com.zing.zalo", setOf("com.facebook.orca"))
        assertFalse(toggleOk)
        assertEquals(setOf("com.facebook.orca"), nextSel)
        assertFalse(SystemProtectionHelper.launchFcmDiagnostics(context))

        // Receivers must short-circuit without re-enabling keep-alive
        BootAndProtectionReceiver().onReceive(context, Intent(Intent.ACTION_LOCKED_BOOT_COMPLETED))
        BootAndProtectionReceiver().onReceive(context, Intent(FcmKeepAliveService.ACTION_RESTART_KEEPALIVE))
        ScreenReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        ScreenReceiver().onReceive(context, Intent(Intent.ACTION_USER_PRESENT))

        assertFalse(PreferencesRepository.isKeepAliveEnabledSync(context))
        assertFalse(FcmKeepAliveService.isRunning)
    }
}
