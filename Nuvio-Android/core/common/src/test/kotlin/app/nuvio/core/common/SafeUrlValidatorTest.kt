package app.nuvio.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeUrlValidatorTest {
    @Test
    fun acceptsHttpsPublicUrl() {
        val result = SafeUrlValidator.validateRemoteUrl("https://v3-cinemeta.strem.io/manifest.json")
        assertTrue(result.isValid)
    }

    @Test
    fun rejectsDangerousSchemes() {
        listOf(
            "javascript:alert(1)",
            "file:///etc/passwd",
            "data:text/plain,hello",
            "content://media/external",
            "intent://example",
        ).forEach { url ->
            assertFalse("Should block $url", SafeUrlValidator.validateRemoteUrl(url).isValid)
        }
    }

    @Test
    fun rejectsPrivateHostsByDefault() {
        assertFalse(SafeUrlValidator.validateRemoteUrl("http://127.0.0.1:7000/manifest.json").isValid)
        assertFalse(SafeUrlValidator.validateRemoteUrl("http://192.168.1.5/manifest.json").isValid)
        assertFalse(SafeUrlValidator.validateRemoteUrl("http://localhost:8080/repo.json").isValid)
        assertTrue(
            SafeUrlValidator.validateRemoteUrl("http://192.168.1.5/manifest.json", allowPrivateNetwork = true).isValid,
        )
    }

    @Test
    fun blocksHttpsToHttpRedirectDowngrade() {
        val res = SafeUrlValidator.isRedirectAllowed(
            originUrl = "https://example.org/manifest.json",
            targetUrl = "http://example.org/manifest.json",
        )
        assertFalse(res.isValid)
    }

    @Test
    fun redactsQueryAndTokenSegments() {
        val redacted = LogRedactor.redactUrl("https://addon.example.org/abcdef1234567890abcdef12/manifest.json?token=secret")
        assertEquals("https://addon.example.org/<redacted>/manifest.json?<redacted>", redacted)
    }
}
