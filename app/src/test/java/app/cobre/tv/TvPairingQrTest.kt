package app.cobre.tv

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI
import java.net.URLDecoder

class TvPairingQrTest {
    @Test fun qrCarriesOnlyShortLivedPairingData() {
        val expires = System.currentTimeMillis() + 5 * 60_000L
        val uri = URI(TvPairingQr.create("http://100.90.80.70:8080", "ABCD-2345", expires))
        val values = uri.rawQuery.orEmpty().split('&').associate { part ->
            val (key, value) = part.split('=', limit = 2)
            key to URLDecoder.decode(value, Charsets.UTF_8.name())
        }
        assertTrue(uri.scheme == "cobre" && uri.host == "tv-pair")
        assertTrue(values["server"] == "http://100.90.80.70:8080")
        assertTrue(values["code"] == "ABCD-2345")
        assertTrue(values["expires"] == expires.toString())
        assertFalse(uri.toString().contains("token", ignoreCase = true))
        assertFalse(uri.toString().contains("password", ignoreCase = true))
    }

    @Test fun rejectsPublicHttpAndInvalidCode() {
        val expires = System.currentTimeMillis() + 60_000L
        assertTrue(runCatching { TvPairingQr.create("http://8.8.8.8:8080", "ABCD-2345", expires) }.isFailure)
        assertTrue(runCatching { TvPairingQr.create("http://192.168.1.4:8080", "INVALID", expires) }.isFailure)
    }
}
