package app.cobre.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TvCoverMemoryTest {
    @Test fun `solta capas conforme o aviso do Android`() {
        val max = 48 * 1024 * 1024
        assertNull(tvCoverBytesToKeep(5, max))
        assertEquals(max / 2, tvCoverBytesToKeep(10, max))
        assertEquals(max / 4, tvCoverBytesToKeep(20, max))
        assertEquals(0, tvCoverBytesToKeep(40, max))
        assertEquals(0, tvCoverBytesToKeep(80, max))
    }
}
