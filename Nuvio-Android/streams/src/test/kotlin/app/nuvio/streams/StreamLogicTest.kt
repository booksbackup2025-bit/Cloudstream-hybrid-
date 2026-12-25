package app.nuvio.streams

import app.nuvio.core.model.PlayableSource
import app.nuvio.core.model.StreamFilter
import app.nuvio.core.model.StreamSortMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamLogicTest {
    @Test
    fun parsesMetadataFromReleaseLabel() {
        val raw = PlayableSource(
            id = "1",
            providerId = "p1",
            providerName = "Provider A",
            sourceName = "Direct",
            url = "https://cdn.example.org/video.mkv?sig=1",
            label = "2160p WEB-DL HEVC Dolby Vision Dual Audio English Hindi 14.5 GB",
        )
        val enriched = StreamLogic.enrich(raw)
        assertEquals(2160, enriched.quality)
        assertEquals("WEB-DL", enriched.sourceType)
        assertEquals("HEVC", enriched.codec)
        assertEquals("DV", enriched.hdr)
        assertTrue("en" in enriched.audioLanguages)
        assertTrue("hi" in enriched.audioLanguages)
        assertTrue(enriched.fileSizeBytes != null && enriched.fileSizeBytes!! > 14_000_000_000L)
    }

    @Test
    fun deduplicateKeepsDistinctHeaderVariants() {
        val a = PlayableSource("1", "p1", "A", "S", "https://cdn.example.org/v.m3u8?t=1", headers = mapOf("Referer" to "https://a.example"))
        val b = PlayableSource("2", "p1", "A", "S", "https://cdn.example.org/v.m3u8?t=1", headers = mapOf("Referer" to "https://b.example"))
        val c = PlayableSource("3", "p1", "A", "S", "https://cdn.example.org/v.m3u8?t=1", headers = mapOf("Referer" to "https://a.example"), label = "1080p WEB-DL")

        val out = StreamLogic.deduplicate(listOf(a, b, c))
        assertEquals(2, out.size)
        assertTrue(out.any { it.label == "1080p WEB-DL" })
    }

    @Test
    fun filterExcludesCamWhenRequestedAndSortsByResolution() {
        val cam = StreamLogic.enrich(PlayableSource("1", "p1", "A", "S", "https://e.org/1", label = "720p CAM"))
        val uhd = StreamLogic.enrich(PlayableSource("2", "p1", "A", "S", "https://e.org/2", label = "2160p BluRay"))
        val hd = StreamLogic.enrich(PlayableSource("3", "p1", "A", "S", "https://e.org/3", label = "1080p WEB-DL"))

        val filtered = StreamLogic.filter(listOf(cam, hd, uhd), StreamFilter(excludeCamOrTs = true))
        val sorted = StreamLogic.sort(filtered, StreamSortMode.HIGHEST_RESOLUTION)
        assertEquals(listOf("2", "3"), sorted.map { it.id })
    }
}
