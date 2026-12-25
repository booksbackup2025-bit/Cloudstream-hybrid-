package app.nuvio.catalog.stremio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StremioAddonNormalizerTest {
    @Test
    fun normalizesStremioDeepLinkAndAppendsManifest() {
        val res = StremioAddonNormalizer.normalizeManifestUrl("stremio://v3-cinemeta.strem.io/")
        assertTrue(res.isValid)
        assertEquals("https://v3-cinemeta.strem.io/manifest.json", res.normalizedUrl)
    }

    @Test
    fun preservesQueryToken() {
        val res = StremioAddonNormalizer.normalizeManifestUrl("https://addon.example.org/base?key=abc123")
        assertTrue(res.isValid)
        assertEquals("https://addon.example.org/base/manifest.json?key=abc123", res.normalizedUrl)
    }

    @Test
    fun rejectsUnsupportedSchemes() {
        assertFalse(StremioAddonNormalizer.normalizeManifestUrl("file:///sdcard/manifest.json").isValid)
        assertFalse(StremioAddonNormalizer.normalizeManifestUrl("javascript:alert(1)").isValid)
    }
}
