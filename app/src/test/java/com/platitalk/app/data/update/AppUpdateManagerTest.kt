package com.platitalk.app.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun `parses valid latest json manifest and detects newer versionCode`() {
        val json = """
            {
              "versionCode": 4,
              "versionName": "1.2.0",
              "apkUrl": "https://github.com/ivnbcode/Platitalk/raw/main/releases/platitalk-v1.2.0.apk",
              "changelog": "Nuevos gráficos y mejoras."
            }
        """.trimIndent()

        val parsed = AppUpdateManager.parseManifestJson(json)
        assertNotNull(parsed)
        assertEquals(4, parsed!!.versionCode)
        assertEquals("1.2.0", parsed.versionName)
        assertEquals("Nuevos gráficos y mejoras.", parsed.changelog)

        assertTrue(AppUpdateManager.isNewerVersion(parsed, currentVersionCode = 3))
        assertFalse(AppUpdateManager.isNewerVersion(parsed, currentVersionCode = 4))
        assertFalse(AppUpdateManager.isNewerVersion(parsed, currentVersionCode = 5))
    }

    @Test
    fun `rejects non-https apkUrl and invalid json safely`() {
        val httpJson = """
            {
              "versionCode": 5,
              "versionName": "1.3.0",
              "apkUrl": "http://example.com/app.apk"
            }
        """.trimIndent()

        assertNull(AppUpdateManager.parseManifestJson(httpJson))
        assertNull(AppUpdateManager.parseManifestJson("{invalid-json"))
        assertNull(AppUpdateManager.parseManifestJson("""{"versionCode":0,"versionName":"1.0.0","apkUrl":"https://github.com/a.apk"}"""))
    }
}
