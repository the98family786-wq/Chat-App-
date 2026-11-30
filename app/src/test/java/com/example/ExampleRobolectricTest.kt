package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.MessageDeliveryStatus
import com.example.data.model.MessageType
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatFileSize
import com.example.ui.theme.resolveDarkTheme
import com.example.util.BiometricLockHelper
import com.example.util.QrCodeHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app_name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("THE98 CHAT", appName)
    }

    @Test
    fun `qr generator creates valid bitmap`() {
        val bmp = QrCodeHelper.generateQrBitmap("THE98-TEST1234", 256)
        assertNotNull(bmp)
        assertEquals(256, bmp!!.width)
        assertEquals(256, bmp.height)
    }

    @Test
    fun `pin hash is deterministic and non empty`() {
        val h1 = BiometricLockHelper.hashPin("1234")
        val h2 = BiometricLockHelper.hashPin("1234")
        assertEquals(64, h1.length)
        assertEquals(h1, h2)
    }

    @Test
    fun `theme mode resolution respects light and dark`() {
        assertTrue(resolveDarkTheme("DARK", 20, 7, systemDark = false))
        assertFalse(resolveDarkTheme("LIGHT", 20, 7, systemDark = true))
    }

    @Test
    fun `format helpers and enums work accurately`() {
        assertEquals("1:05", formatDurationMs(65_000L))
        assertEquals("2.0 MB", formatFileSize(2L * 1024L * 1024L))
        assertEquals(MessageType.VOICE, MessageType.fromRaw("VOICE"))
        assertEquals(MessageDeliveryStatus.READ, MessageDeliveryStatus.fromRaw("READ"))
    }
}
