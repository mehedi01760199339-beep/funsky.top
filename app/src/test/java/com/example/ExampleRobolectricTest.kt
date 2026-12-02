package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.util.DownloadHelper
import com.example.util.UserAgentBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("FunSky", appName)
  }

  @Test
  fun `download helper resolves exact filenames`() {
    assertEquals(
      "invoice report.pdf",
      DownloadHelper.resolveFileName(
        url = "https://funsky.top/download?id=5",
        contentDisposition = "attachment; filename*=UTF-8''invoice%20report.pdf",
        mimeType = "application/pdf",
      ),
    )
    assertEquals(
      "photo.png",
      DownloadHelper.resolveFileName(
        url = "blob:https://funsky.top/abc-123",
        contentDisposition = null,
        mimeType = "image/png",
        preferredName = "photo",
      ),
    )
  }

  @Test
  fun `user agent includes FunSky token`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val ua = UserAgentBuilder.build(context)
    assertTrue(ua.contains("FunSky"))
  }
}
