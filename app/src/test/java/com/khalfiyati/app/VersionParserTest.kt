package com.khalfiyati.app

import com.khalfiyati.app.update.UpdateInfo
import com.khalfiyati.app.update.VersionParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionParserTest {

    @Test
    fun parseVersionJson_readsAllFields() {
        val json = """
            {
              "versionCode": 3,
              "versionName": "1.2.0",
              "apkUrl": "https://github.com/moudfadil/Khalfiyati/releases/download/v1.2.0/Khalfiyati.apk",
              "fileSizeBytes": 1900000,
              "publishedAt": "2026-12-26T22:00:00Z",
              "notes": "تحسينات في التحديث التلقائي"
            }
        """.trimIndent()

        val parsed = VersionParser.parseVersionJson(json)
        assertNotNull(parsed)
        assertEquals(3, parsed!!.versionCode)
        assertEquals("1.2.0", parsed.versionName)
        assertEquals("1.8 MB", parsed.formattedSize())
        assertTrue(parsed.apkUrl.endsWith(".apk"))
    }

    @Test
    fun parseGitHubReleaseJson_extractsApkAndVersionCode() {
        val json = """
            {
              "tag_name": "v1.3.0",
              "body": "إصدار جديد\n- versionCode: 4",
              "published_at": "2026-12-26T22:00:00Z",
              "assets": [
                {
                  "name": "version.json",
                  "browser_download_url": "https://example.com/version.json",
                  "size": 200
                },
                {
                  "name": "Khalfiyati.apk",
                  "browser_download_url": "https://github.com/moudfadil/Khalfiyati/releases/download/v1.3.0/Khalfiyati.apk",
                  "size": 2097152
                }
              ]
            }
        """.trimIndent()

        val parsed = VersionParser.parseGitHubReleaseJson(json)
        assertNotNull(parsed)
        assertEquals(4, parsed!!.versionCode)
        assertEquals("1.3.0", parsed.versionName)
        assertEquals("2.0 MB", parsed.formattedSize())
    }

    @Test
    fun isNewer_comparesVersionCodeFirstThenSemver() {
        val newerCode = UpdateInfo(3, "1.1.0", "", "https://example.com/app.apk")
        val sameCode = UpdateInfo(2, "1.1.0", "", "https://example.com/app.apk")
        val olderCode = UpdateInfo(1, "2.0.0", "", "https://example.com/app.apk")
        val newerSemverOnly = UpdateInfo(0, "1.2.0", "", "https://example.com/app.apk")

        assertTrue(VersionParser.isNewer(newerCode, 2, "1.1.0"))
        assertFalse(VersionParser.isNewer(sameCode, 2, "1.1.0"))
        assertFalse(VersionParser.isNewer(olderCode, 2, "1.1.0"))
        assertTrue(VersionParser.isNewer(newerSemverOnly, 2, "1.1.0"))
    }
}
