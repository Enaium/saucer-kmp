package cn.enaium.saucer

import java.nio.file.Files
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SaucerJvmTest {
    @Test
    fun versionIsReported() {
        assertEquals("8.2.0", Saucer.version)
    }

    @Test
    fun urlParsingWorks() {
        val url = Url.parse("https://user:secret@example.com:8443/some/path")
        try {
            assertEquals("https", url.scheme)
            assertEquals("example.com", url.host)
            assertEquals(8443, url.port)
            // GLib's g_uri_get_user() returns the whole userinfo (user:password)
            // on Linux, while NSURL exposes the two components separately.
            if (url.password.isEmpty()) {
                assertEquals("user:secret", url.user)
            } else {
                assertEquals("user", url.user)
                assertEquals("secret", url.password)
            }
            assertTrue(url.path.contains("some/path"))
            assertEquals("https://user:secret@example.com:8443/some/path", url.string)
        } finally {
            url.close()
        }
    }

    @Test
    fun fileUrlAndStashWork() {
        val file = Files.createTempFile("saucer-kmp-test", ".txt")
        try {
            val url = Url.fromPath(file.toString())
            try {
                assertEquals("file", url.scheme)
            } finally {
                url.close()
            }
        } finally {
            Files.deleteIfExists(file)
        }

        Stash.fromString("hello saucer").use { stash ->
            assertEquals(12, stash.size.toInt())
            assertEquals("hello saucer", stash.data.decodeToString())
            assertNotNull(stash.copy().use { it.data })
        }
    }

    @Test
    fun schemeResponseRoundTripWorks() {
        SchemeResponse.create("ok".encodeToByteArray(), "text/plain").use { response ->
            response.header("X-Test", "1")
            response.status(200)
        }
    }
}
