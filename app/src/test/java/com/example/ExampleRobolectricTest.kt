package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {
    @Test
    fun appNameMatchesRussianTitle() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Супер-Пупер Змейка", appName)
    }

    @Test
    fun mainActivityLaunchesWithoutCrash() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).create()
        val activity = controller.get()
        assertNotNull(activity)
        controller.destroy()
    }

    @Test
    fun safeFirebaseAuthNeverThrowsOnStartup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Must return either a valid FirebaseAuth or null without throwing IllegalStateException
        com.example.firebase.safeFirebaseAuth(context)
    }

    @Test
    fun adminDeviceHashMatchesExpectedFormat() {
        val hash = com.example.firebase.AdminDeviceManager.computeSaltedHash(
            packageName = "com.aistudio.supersnake.vkrpmz",
            androidId = "deadbeef12345678"
        )
        assertEquals(64, hash.length)
        assertEquals(
            "${hash.take(4).uppercase()}…${hash.takeLast(4).uppercase()}",
            com.example.firebase.AdminDeviceManager.shortFingerprint(hash)
        )
    }
}
