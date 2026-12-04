package cn.enaium.saucer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SaucerCommonTest {
    @Test
    fun versionIsReported() {
        assertEquals("8.2.0", Saucer.version)
        assertTrue(Saucer.version.isNotEmpty())
    }

    @Test
    fun urlRoundTrips() {
        val url = Url.parse("https://example.com:8443/path")
        try {
            assertEquals("https", url.scheme)
            assertEquals("example.com", url.host)
            assertEquals(8443, url.port)
            assertTrue(url.path.contains("path"))
        } finally {
            url.close()
        }
    }

    @Test
    fun stashCopiesBytes() {
        val stash = Stash.fromString("saucer")
        try {
            assertEquals(6, stash.size.toInt())
            assertEquals("saucer", stash.data.decodeToString())
        } finally {
            stash.close()
        }
    }
}
