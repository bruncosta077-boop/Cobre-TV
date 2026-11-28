package app.cobre.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvNetworkEndpointTest {
    @Test fun tailscaleSingleHostBuildsBothServiceOrigins() {
        assertEquals(
            "http://100.90.80.70:8080" to "http://100.90.80.70:8787",
            TvNetworkEndpoint.tailscaleOrigins("100.90.80.70"),
        )
        assertEquals(
            "http://desktop-name.example-tailnet.ts.net:8080" to "http://desktop-name.example-tailnet.ts.net:8787",
            TvNetworkEndpoint.tailscaleOrigins("desktop-name.example-tailnet.ts.net"),
        )
    }

    @Test fun tailscaleShortcutRejectsAnythingElse() {
        listOf("8.8.8.8", "100.63.0.1", "desktop.local", "http://100.90.80.70", "100.90.80.70:8080")
            .forEach { assertTrue(runCatching { TvNetworkEndpoint.tailscaleOrigins(it) }.isFailure) }
    }

    @Test fun acceptsLocalAndTailscaleHttpHosts() {
        listOf(
            "http://192.168.1.20:8787",
            "http://10.0.0.4:8787",
            "http://100.64.0.1:8787",
            "http://100.127.255.254:8787",
            "http://desktop-name.example-tailnet.ts.net:8787",
        ).forEach { assertEquals(it, TvNetworkEndpoint.normalize(it, "Desktop")) }
    }

    @Test fun addsServicePortsWhenUserEntersOnlyAnAddress() {
        assertEquals("http://100.82.9.13:8080", TvNetworkEndpoint.normalizeServer("http://100.82.9.13"))
        assertEquals("http://100.82.9.13:8787", TvNetworkEndpoint.normalizeDesktop("http://100.82.9.13"))
        assertEquals("http://192.168.15.3:8080", TvNetworkEndpoint.normalizeServer("http://192.168.15.3"))
        assertEquals("http://192.168.15.3:8787", TvNetworkEndpoint.normalizeDesktop("http://192.168.15.3"))
        assertEquals("http://100.82.9.13:9090", TvNetworkEndpoint.normalizeServer("http://100.82.9.13:9090"))
    }

    @Test fun acceptsPublicHttpsButRejectsPublicHttp() {
        assertEquals("https://music.example.com:8787", TvNetworkEndpoint.normalize("https://music.example.com:8787", "Desktop"))
        assertFalse(TvNetworkEndpoint.isAllowedHttpHost("8.8.8.8"))
        assertFalse(TvNetworkEndpoint.isAllowedHttpHost("100.63.255.255"))
        assertFalse(TvNetworkEndpoint.isAllowedHttpHost("100.128.0.1"))
    }

    @Test fun rejectsCredentialsPathsQueriesAndFragments() {
        listOf(
            "http://user:pass@192.168.1.20:8787",
            "http://192.168.1.20:8787/path",
            "http://192.168.1.20:8787?token=secret",
            "http://192.168.1.20:8787#fragment",
            "http://192.168.1.20:99999",
            "http://desktop.ts.net.evil.com:8787",
        ).forEach { address ->
            assertTrue("Expected rejection for $address", runCatching { TvNetworkEndpoint.normalize(address, "Desktop") }.isFailure)
        }
    }
}
