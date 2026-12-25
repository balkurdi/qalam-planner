package com.qalam.booxplanner.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun parsesCustomJsonUpdateManifest() {
        val json = """
            {
              "versionCode": 3,
              "versionName": "1.2.0",
              "apkUrl": "https://example.com/QalamPlanner-v1.2.0.apk",
              "changelog": "Faster ink and wider canvas"
            }
        """.trimIndent()
        val info = AppUpdater.parseReleaseJson(json)
        assertEquals(3, info.versionCode)
        assertEquals("1.2.0", info.versionName)
        assertEquals("https://example.com/QalamPlanner-v1.2.0.apk", info.apkUrl)
        assertTrue(info.isNewerThan(currentCode = 2, currentName = "1.1.0"))
        assertFalse(info.isNewerThan(currentCode = 3, currentName = "1.2.0"))
    }

    @Test
    fun parsesGitHubReleaseJsonAndFindsApkAsset() {
        val ghJson = """
            {
              "tag_name": "v1.3.0",
              "body": "BOOX Note Air 6C improvements",
              "assets": [
                { "name": "checksums.txt", "browser_download_url": "https://github.com/u/r/releases/download/v1.3.0/checksums.txt" },
                { "name": "QalamPlanner-v1.3.0-release.apk", "browser_download_url": "https://github.com/u/r/releases/download/v1.3.0/QalamPlanner-v1.3.0-release.apk" }
              ]
            }
        """.trimIndent()
        val info = AppUpdater.parseReleaseJson(ghJson)
        assertEquals("1.3.0", info.versionName)
        assertTrue(info.apkUrl.endsWith("QalamPlanner-v1.3.0-release.apk"))
        assertTrue(info.isNewerThan(currentCode = 2, currentName = "1.1.0"))
        assertFalse(info.isNewerThan(currentCode = 2, currentName = "1.3.0"))
    }
}
