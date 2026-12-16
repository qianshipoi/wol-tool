package com.qianshi.woltool.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateManagerTest {

    @Test
    fun `detects newer major minor and patch versions`() {
        assertTrue(UpdateManager.isNewerVersion("v2.0.0", "1.9.9"))
        assertTrue(UpdateManager.isNewerVersion("v1.4.0", "1.3.9"))
        assertTrue(UpdateManager.isNewerVersion("v1.3.1", "1.3.0"))
        assertTrue(UpdateManager.isNewerVersion("1.4", "1.3.0"))
    }

    @Test
    fun `does not treat equal or older versions as updates`() {
        assertFalse(UpdateManager.isNewerVersion("v1.3.0", "1.3.0"))
        assertFalse(UpdateManager.isNewerVersion("1.3", "1.3.0"))
        assertFalse(UpdateManager.isNewerVersion("v1.2.9", "1.3.0"))
    }

    @Test
    fun `ignores prerelease suffix when comparing numeric versions`() {
        assertTrue(UpdateManager.isNewerVersion("v1.4.0-beta1", "1.3.0"))
        assertFalse(UpdateManager.isNewerVersion("v1.3.0-rc1", "1.3.0"))
    }

    @Test
    fun `rejects an unparseable remote tag`() {
        assertFalse(UpdateManager.isNewerVersion("latest", "1.3.0"))
        assertFalse(UpdateManager.isNewerVersion("", "1.3.0"))
    }

    @Test
    fun `parseRelease prefers the WolTool APK asset`() {
        val release = UpdateManager.parseRelease(
            """
            {
              "tag_name": "v1.4.0",
              "html_url": "https://github.com/qianshipoi/wol-tool/releases/tag/v1.4.0",
              "body": " 更新说明 ",
              "assets": [
                {"name": "notes.txt", "browser_download_url": "https://example.com/notes.txt"},
                {"name": "other.apk", "browser_download_url": "https://example.com/other.apk"},
                {"name": "WolTool-1.4.0.apk", "browser_download_url": "https://example.com/WolTool-1.4.0.apk"}
              ]
            }
            """.trimIndent(),
        )
        assertEquals("v1.4.0", release.tagName)
        assertEquals("WolTool-1.4.0.apk", release.apkName)
        assertEquals("https://example.com/WolTool-1.4.0.apk", release.apkUrl)
        assertEquals("更新说明", release.notes)
    }

    @Test
    fun `parseRelease supports releases without an APK asset`() {
        val release = UpdateManager.parseRelease(
            """
            {
              "tag_name": "v1.4.0",
              "html_url": "https://github.com/qianshipoi/wol-tool/releases/tag/v1.4.0",
              "assets": []
            }
            """.trimIndent(),
        )
        assertNull(release.apkUrl)
        assertNull(release.apkName)
        assertEquals("", release.notes)
    }
}
