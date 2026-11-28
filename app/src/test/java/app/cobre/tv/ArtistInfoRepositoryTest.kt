package app.cobre.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistInfoRepositoryTest {
    @Test fun readsArtistSummaryAndKeepsOnlySafeHttpsArticleLinks() {
        val info = ArtistInfoRepository.parseSummary(
            """{"type":"standard","title":"Steely Dan","description":"American rock band","extract":"Steely Dan is an American rock band formed in 1972. Its founders were Walter Becker and Donald Fagen.","content_urls":{"desktop":{"page":"https://en.wikipedia.org/wiki/Steely_Dan"}}}""",
            "en",
        )

        requireNotNull(info)
        assertEquals("Steely Dan", info.title)
        assertEquals("American rock band", info.description)
        assertEquals("en", info.language)
        assertTrue(info.articleUrl!!.startsWith("https://"))
    }

    @Test fun ignoresDisambiguationOrEmptyPages() {
        assertNull(ArtistInfoRepository.parseSummary("""{"type":"disambiguation","title":"Rush","extract":"Several bands share this name."}""", "en"))
        assertNull(ArtistInfoRepository.parseSummary("""{"type":"standard","title":"Unknown","extract":""}""", "pt"))
    }
}
