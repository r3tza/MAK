package dev.retza.mak.ui

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.retza.mak.update.DataStoreUpdatePreferences
import dev.retza.mak.update.UpdateAvailabilityNotifier
import dev.retza.mak.update.UpdateInfo
import dev.retza.mak.update.UPDATE_NOTIFICATION_CHANNEL_ID
import dev.retza.mak.update.ensureUpdateChannel
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.job
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UpdateAvailabilityNotifierTest {
    @Test
    fun postsOncePerVersionPersistsAcrossNotifierInstancesAndOpensUpdateRoute() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        grantNotificationPermission(context)
        ensureUpdateChannel(context)

        val file = File(context.cacheDir, "update-notifications-${System.nanoTime()}.preferences_pb")
        val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = PreferenceDataStoreFactory.create(scope = storeScope, produceFile = { file })
        val preferences = DataStoreUpdatePreferences(store)
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.cancel("mak_available_update", 0x4d414b20)
        val channel = manager.getNotificationChannel(UPDATE_NOTIFICATION_CHANNEL_ID)
        assertEquals("Aktualizacje aplikacji", channel.name)
        assertEquals("Powiadomienia o dostępnych wersjach MAK.", channel.description)
        assertTrue(channel.importance != NotificationManager.IMPORTANCE_NONE)

        try {
            runBlocking { preferences.setAutomaticChecks(true) }
            val firstNotifier = UpdateAvailabilityNotifier(context, preferences)
            assertTrue(runBlocking { firstNotifier.notifyIfNeeded(updateInfo(501, "0.5.1")) })

            val posted = manager.activeNotifications.single { active ->
                active.notification.extras.getString(Notification.EXTRA_TITLE) == "Dostępna aktualizacja MAK"
            }
            assertEquals("mak_available_update", posted.tag)
            assertEquals(0x4d414b20, posted.id)
            assertEquals("Wersja 0.5.1 jest gotowa do pobrania.", posted.notification.extras.getString(Notification.EXTRA_TEXT))
            assertEquals(dev.retza.mak.R.drawable.ic_notification, posted.notification.smallIcon.resId)
            assertEquals(
                androidx.core.content.ContextCompat.getColor(context, dev.retza.mak.R.color.mak_poppy),
                posted.notification.color
            )
            assertNotNull(posted.notification.contentIntent)

            val secondNotifier = UpdateAvailabilityNotifier(context, preferences)
            assertFalse(runBlocking { secondNotifier.notifyIfNeeded(updateInfo(501, "0.5.1")) })
            assertTrue(runBlocking { secondNotifier.notifyIfNeeded(updateInfo(502, "0.5.2")) })
            runBlocking { preferences.setAutomaticChecks(false) }
            assertFalse(runBlocking { secondNotifier.notifyIfNeeded(updateInfo(503, "0.5.3")) })

            val latest = manager.activeNotifications.single { active ->
                active.notification.extras.getString(Notification.EXTRA_TITLE) == "Dostępna aktualizacja MAK"
            }
            assertEquals("Wersja 0.5.2 jest gotowa do pobrania.", latest.notification.extras.getString(Notification.EXTRA_TEXT))
            val contentIntent = latest.notification.contentIntent!!
            contentIntent.send()
            assertTrue("Notification PendingIntent did not open the update route", waitForText("Aktualizacja"))
            shell("input keyevent KEYCODE_BACK")
            assertTrue("Back did not return to MAK", waitForText("MAK"))
            contentIntent.send()
            assertTrue("Notification PendingIntent did not reopen the update route", waitForText("Aktualizacja"))
        } finally {
            manager.cancel("mak_available_update", 0x4d414b20)
            runBlocking { storeScope.coroutineContext.job.cancelAndJoin() }
            file.delete()
        }
    }

    private fun grantNotificationPermission(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val descriptor = instrumentation.uiAutomation.executeShellCommand(
            "pm grant ${context.packageName} ${Manifest.permission.POST_NOTIFICATIONS}"
        )
        android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes() }
    }

    private fun updateInfo(code: Int, name: String) = UpdateInfo(
        versionCode = code,
        versionName = name,
        apkUrl = "https://github.com/r3tza/MAK/releases/download/$name/app-release.apk",
        sha256 = "a".repeat(64),
        minSdk = 31
    )

    private fun waitForText(expected: String, timeoutMillis: Long = 20_000L): Boolean {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val deadline = SystemClock.uptimeMillis() + timeoutMillis
        while (SystemClock.uptimeMillis() < deadline) {
            if (findText(automation.rootInActiveWindow, expected)) return true
            SystemClock.sleep(150L)
        }
        return false
    }

    private fun findText(node: AccessibilityNodeInfo?, expected: String): Boolean {
        if (node == null) return false
        if (node.text?.toString() == expected) return true
        return (0 until node.childCount).any { index -> findText(node.getChild(index), expected) }
    }

    private fun shell(command: String) {
        val descriptor = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes() }
    }
}
