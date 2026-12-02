package app.cobre.tv

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class TvAccentContrastTest {
    @Test fun albumColorsStayReadableOnLightAndDarkBackgrounds() {
        val samples = listOf(Color.Black, Color.White, Color(0xFF0011CC), Color(0xFF662200), Color(0xFF008822))
        for (light in listOf(false, true)) {
            val background = if (light) Color(0xFFF4F1EC) else Color(0xFF0C0B0A)
            for (sample in samples) {
                val accent = tvReadableAccent(sample, light)
                val a = accent.luminance()
                val b = background.luminance()
                assertTrue((maxOf(a, b) + .05f) / (minOf(a, b) + .05f) >= 4.5f)
            }
        }
    }
}

