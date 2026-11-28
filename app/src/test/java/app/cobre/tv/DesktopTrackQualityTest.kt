package app.cobre.tv

import org.junit.Assert.assertEquals
import org.junit.Test

class DesktopTrackQualityTest {
    @Test fun losslessTrackShowsActualContainerAndResolution() {
        val track = DesktopTrack(1, "Song", "Artist", "Album", 2024, 200, 1,
            format = "FLAC", codec = "FLAC", sampleRateHz = 96000, bitDepth = 24,
            lossless = true, hiRes = true, qualitySpec = "24 bit · 96 kHz")
        assertEquals("FLAC · 24 bit · 96 kHz", track.qualityLabel)
    }

    @Test fun lossyTrackShowsBitrateWhenAvailable() {
        val track = DesktopTrack(1, "Song", "Artist", "Album", 2024, 200, 1,
            format = "MP3", codec = "MPEG Layer 3", bitrateKbps = 320, qualitySpec = "320 kbps")
        assertEquals("MP3 · 320 kbps", track.qualityLabel)
    }

    @Test fun m4aContainerUsesActualAlacCodecWhenDesktopProvidesIt() {
        val track = DesktopTrack(1, "Song", "Artist", "Album", 2024, 200, 1,
            format = "M4A", codec = "ALAC", lossless = true, qualitySpec = "16 bit · 44.1 kHz")
        assertEquals("ALAC (M4A) · 16 bit · 44.1 kHz", track.qualityLabel)
    }

    @Test fun legacyDesktopResponseStillShowsFormatOnly() {
        val track = DesktopTrack(1, "Song", "Artist", "Album", 2024, 200, 1)
        assertEquals("", track.qualityLabel)
    }
}
