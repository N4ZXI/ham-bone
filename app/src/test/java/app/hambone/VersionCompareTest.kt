package app.hambone

import app.hambone.data.Updater
import org.junit.Assert.assertEquals
import org.junit.Test

class VersionCompareTest {

    @Test
    fun sameVersionIsEqual() {
        assertEquals(0, Updater.compareVersions("1.6.2", "1.6.2"))
        assertEquals(0, Updater.compareVersions("v1.6.2", "1.6.2"))
    }

    @Test
    fun newerReleaseIsFound() {
        assertEquals(1, Updater.compareVersions("1.6.10", "1.6.9"))
        assertEquals(1, Updater.compareVersions("1.7.0", "1.6.2"))
        assertEquals(1, Updater.compareVersions("2.0", "1.9.9"))
    }

    @Test
    fun olderReleaseIsSeen() {
        assertEquals(-1, Updater.compareVersions("1.6.1", "1.6.2"))
        assertEquals(-1, Updater.compareVersions("1.5.0", "1.6.2"))
    }

    @Test
    fun gitHubReplyGivesTheApk() {
        val reply = """
            {"tag_name":"v1.6.1","assets":[
              {"name":"notes.txt","browser_download_url":"https://example.com/notes.txt"},
              {"name":"HamBone-1.6.1.apk","browser_download_url":
                "https://github.com/N4ZXI/ham-bone/releases/download/v1.6.1/HamBone-1.6.1.apk"}
            ]}
        """.trimIndent()
        val release = Updater.parseRelease(reply)
        assertEquals("1.6.1", release?.version)
        assertEquals("HamBone-1.6.1.apk", release?.apkName)
        assertEquals(
            "https://github.com/N4ZXI/ham-bone/releases/download/v1.6.1/HamBone-1.6.1.apk",
            release?.apkUrl,
        )
    }

    @Test
    fun replyWithoutApkGivesNothing() {
        assertEquals(null, Updater.parseRelease("{\"tag_name\":\"v2.0.0\",\"assets\":[]}"))
    }

    @Test
    fun releaseTagLosesItsV() {
        assertEquals("1.6.1", Updater.versionOf("v1.6.1"))
        assertEquals("1.6.1", Updater.versionOf(" 1.6.1 "))
    }
}
