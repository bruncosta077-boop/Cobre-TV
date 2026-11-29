package app.cobre.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TvAudioDspTest {
    @Test
    fun flatPeakingBandIsTransparent() {
        val filter = PeakingBiquad.create(sampleRate = 48_000, frequencyHz = 1_000f, q = 1f, gainDb = 0f)
        val samples = listOf(0.25f, -0.5f, 0.75f, -0.125f, 0f)
        samples.forEach { sample -> assertEquals(sample, filter.process(sample), 0.00001f) }
    }

    @Test
    fun boostedAndCutFiltersRemainFinite() {
        for (gain in listOf(-9f, 9f)) {
            val filter = PeakingBiquad.create(sampleRate = 48_000, frequencyHz = 5_000f, q = 2f, gainDb = gain)
            repeat(48_000) { index ->
                val sample = (kotlin.math.sin(index * 0.07) * 0.5).toFloat()
                val output = filter.process(sample)
                assertTrue("Filter output should remain finite", output.isFinite())
            }
        }
    }
}
