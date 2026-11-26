package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.QrCodeHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app name string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("EquiGestão Pro", appName)
  }

  @Test
  fun `qr code helper encodes and parses horse payload`() {
    val payload = QrCodeHelper.buildHorseQrPayload("org_123", "horse_456")
    assertEquals("EQUIGESTAO://horse/org_123/horse_456", payload)
    assertEquals("horse_456", QrCodeHelper.parseHorseIdFromQr(payload))
    val bmp = QrCodeHelper.generateQrBitmap(payload, 128)
    assertEquals(128, bmp.width)
    assertEquals(128, bmp.height)
    assertNotNull(QrCodeHelper.decodeQrFromBitmap(bmp))
  }
}
