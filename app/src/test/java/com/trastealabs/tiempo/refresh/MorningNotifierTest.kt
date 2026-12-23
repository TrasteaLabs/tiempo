package com.trastealabs.tiempo.refresh

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.trastealabs.tiempo.domain.MorningText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** 029 (F14): la misma comprobación para avisar y para Ajustes, que mira también el canal. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class MorningNotifierTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val text = MorningText("Hoy 9° a 18°", "Mañana fresca.", withAi = false)

    @Test fun `sin canal todavia se puede avisar, y con el canal apagado no`() {
        shadowOf(manager).setNotificationsEnabled(true)
        assertTrue("el canal se crea al avisar la primera vez", MorningNotifier.canPost(context))
        assertTrue(MorningNotifier.post(context, text))
        assertTrue(MorningNotifier.canPost(context))

        manager.deleteNotificationChannel(MorningNotifier.CHANNEL_ID)
        manager.cancelAll()
        manager.createNotificationChannel(
            NotificationChannel(MorningNotifier.CHANNEL_ID, "Parte de la mañana", NotificationManager.IMPORTANCE_NONE),
        )
        assertFalse(MorningNotifier.canPost(context))
        assertFalse(MorningNotifier.post(context, text))
        assertEquals(0, shadowOf(manager).size())
    }

    @Test fun `con las notificaciones de la app apagadas no se puede`() {
        shadowOf(manager).setNotificationsEnabled(false)
        assertFalse(MorningNotifier.canPost(context))
    }
}
