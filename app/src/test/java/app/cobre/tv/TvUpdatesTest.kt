package app.cobre.tv

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.StringReader
import java.net.URI

class TvUpdatesTest {
    private val digest = "sha256:" + "a".repeat(64)

    private fun release(version: String, hash: String = digest, url: String? = null, draft: Boolean = false): JSONObject =
        JSONObject().put("tag_name", "v$version").put("body", "Notas $version").put("draft", draft)
            .put("prerelease", '-' in version).put("assets", JSONArray().put(JSONObject()
                .put("name", "Cobre-TV-$version.apk").put("size", 1_000_000).put("digest", hash)
                .put("browser_download_url", url ?: "$TV_RELEASES/download/v$version/Cobre-TV-$version.apk")))

    @Test fun selectsNewestReleaseWithTrustedAssetAndDigest() {
        val releases = JSONArray().put(release("0.26.0-rc.2")).put(release("0.27.0-rc.10"))
            .put(release("0.27.0-rc.2")).put(release("0.30.0", draft = true))
            .put(release("0.32.0", hash = "")).put(release("0.28.0", url = "https://github.com/third-party/Cobre-TV.apk"))
        val update = selectTvUpdate(releases, "0.26.0-rc.1")
        assertEquals("0.27.0-rc.10", update?.version)
        assertEquals(digest.removePrefix("sha256:"), update?.sha256)
        assertEquals("Notas 0.27.0-rc.10", update?.notes)
        assertNull(selectTvUpdate(releases, "0.27.0"))
    }

    @Test fun stableVersionRanksAboveTheSameReleaseCandidate() {
        val releases = JSONArray().put(release("0.27.0-rc.9")).put(release("0.27.0"))
            .put(release("0.28.0-rc.1"))
        assertEquals("0.27.0", selectTvUpdate(releases, "0.26.0")?.version)
        assertTrue(compareTvVersions("0.27.0", "0.27.0-rc.9") > 0)
    }

    @Test fun assetRedirectsStayOnAllowedHttpsHosts() {
        assertTrue(trustedTvAssetLocation(URI("https://release-assets.githubusercontent.com/example?sig=example")))
        assertTrue(trustedTvAssetLocation(URI("$TV_RELEASES/download/v0.27.0/Cobre-TV-0.27.0.apk")))
        assertFalse(trustedTvAssetLocation(URI("http://release-assets.githubusercontent.com/example")))
        assertFalse(trustedTvAssetLocation(URI("https://release-assets.githubusercontent.com.example.net/example")))
        assertFalse(trustedTvAssetLocation(URI("https://release-assets.githubusercontent.com:8443/example")))
        assertFalse(trustedTvAssetLocation(URI("https://github.com/third-party/releases/download/example.apk")))
        assertFalse(trustedTvAssetLocation(URI("https://user@release-assets.githubusercontent.com/example")))
    }

    @Test fun backupNeverChangesAddressesOfAnActivePairing() {
        val backup = readTvSettingsBackup(StringReader(
            """{"format":"cobre-tv-settings","schema":1,"serverAddress":"http://192.168.1.20","desktopAddress":"http://192.168.1.21"}"""
        ))
        val protected = tvRestoredAddresses(backup, "http://192.168.1.2:8080", "http://192.168.1.2:8787", true)
        assertTrue(protected.retainedPairing)
        assertNull(protected.server)
        assertNull(protected.desktop)
        val emptyProfile = tvRestoredAddresses(backup, "", "", false)
        assertEquals("http://192.168.1.20:8080", emptyProfile.server)
        assertEquals("http://192.168.1.21:8787", emptyProfile.desktop)
        assertFalse(emptyProfile.retainedPairing)
    }

    @Test(expected = IllegalArgumentException::class)
    fun backupReaderRejectsAnOversizedFile() {
        readTvSettingsBackup(StringReader(" ".repeat(2 * 1024 * 1024 + 1)))
    }
}
