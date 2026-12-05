package app.cobre.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TvPhoneLibraryTest {
    @Test fun requiresPrivateHttpsWithoutCredentialsOrPath() {
        assertEquals("192.168.1.20", privatePhoneOrigin("https://192.168.1.20:42355").host)
        for (origin in listOf("http://192.168.1.20:42355", "https://192.168.1.20:42355/path",
            "https://login@192.168.1.20:42355", "https://8.8.8.8:42355", "https://127.0.0.1:42355",
            "https://192.168.1.20:42355?token=unexpected", "https://192.168.1.20:42355#fragment")) {
            assertThrows(IllegalArgumentException::class.java) { privatePhoneOrigin(origin) }
        }
    }

    @Test fun checksThatThePeerReturnedTheRequestedBytes() {
        assertTrue(validPhoneContentRange("bytes 1536-2047/4096", 1536, 512))
        assertFalse(validPhoneContentRange("bytes 0-2047/4096", 1536, 512))
        assertFalse(validPhoneContentRange("bytes 1536-2047/4096", 1536, 511))
        assertFalse(validPhoneContentRange("bytes 1536-4096/4096", 1536, 2561))
    }
}
