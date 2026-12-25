package app.nuvio.streams

import app.nuvio.core.model.PlayableSource
import app.nuvio.core.model.StreamFilter
import app.nuvio.core.model.StreamSortMode

/**
 * Pure-Kotlin stream label parser, deduplicator, filter engine, and sorter.
 * Uses bounded, linear-safe regexes to avoid catastrophic backtracking on provider text.
 */
object StreamLogic {
    private val resolutionRegex = Regex("""\b(2160|1440|1080|720|576|480|360)[pi]?\b|\b(4k|uhd)\b""", RegexOption.IGNORE_CASE)
    private val codecRegex = Regex("""\b(av1|hevc|x265|h\.?265|avc|x264|h\.?264)\b""", RegexOption.IGNORE_CASE)
    private val hdrRegex = Regex("""\b(dolby\s*vision|dovi|dv|hdr10\+|hdr10|hdr)\b""", RegexOption.IGNORE_CASE)
    private val sourceTypeRegex = Regex("""\b(remux|blu-?ray|bdrip|web-?dl|webrip|hdtv|dvdrip|cam|ts|hdcam|telesync)\b""", RegexOption.IGNORE_CASE)
    private val sizeRegex = Regex("""\b(\d+(?:\.\d{1,2})?)\s*(gb|mb)\b""", RegexOption.IGNORE_CASE)
    private val languageRegex = Regex(
        """\b(english|eng|hindi|hin|bengali|ben|spanish|spa|french|fre|fra|german|ger|deu|japanese|jpn|korean|kor|italian|ita|portuguese|por|dual\s*audio|multi)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun enrich(raw: PlayableSource): PlayableSource {
        val text = listOfNotNull(raw.label, raw.sourceName).joinToString(" ").take(512)
        return raw.copy(
            quality = raw.quality ?: parseResolution(text),
            codec = raw.codec ?: parseCodec(text),
            hdr = raw.hdr ?: parseHdr(text),
            sourceType = raw.sourceType ?: parseSourceType(text),
            fileSizeBytes = raw.fileSizeBytes ?: parseSizeBytes(text),
            audioLanguages = raw.audioLanguages.ifEmpty { parseLanguages(text) },
        )
    }

    fun parseResolution(text: String): Int? {
        val match = resolutionRegex.find(text.take(512)) ?: return null
        val numeric = match.groupValues[1]
        if (numeric.isNotEmpty()) return numeric.toIntOrNull()
        return if (match.groupValues[2].isNotEmpty()) 2160 else null
    }

    fun parseCodec(text: String): String? = when (codecRegex.find(text.take(512))?.value?.lowercase()) {
        "av1" -> "AV1"
        "hevc", "x265", "h265", "h.265" -> "HEVC"
        "avc", "x264", "h264", "h.264" -> "AVC"
        else -> null
    }

    fun parseHdr(text: String): String? {
        val raw = hdrRegex.find(text.take(512))?.value?.lowercase() ?: return null
        return when {
            raw.contains("dolby") || raw == "dovi" || raw == "dv" -> "DV"
            raw == "hdr10+" -> "HDR10+"
            raw == "hdr10" -> "HDR10"
            else -> "HDR"
        }
    }

    fun parseSourceType(text: String): String? {
        val raw = sourceTypeRegex.find(text.take(512))?.value?.lowercase() ?: return null
        return when {
            raw == "remux" -> "REMUX"
            raw.startsWith("blu") || raw == "bdrip" -> "BluRay"
            raw.startsWith("web-d") || raw == "webdl" -> "WEB-DL"
            raw == "webrip" -> "WEBRip"
            raw == "hdtv" -> "HDTV"
            raw == "dvdrip" -> "DVD"
            raw == "cam" || raw == "hdcam" || raw == "ts" || raw == "telesync" -> "CAM"
            else -> null
        }
    }

    fun parseSizeBytes(text: String): Long? {
        val match = sizeRegex.find(text.take(512)) ?: return null
        val amount = match.groupValues[1].toDoubleOrNull() ?: return null
        val unit = match.groupValues[2].lowercase()
        val multiplier = if (unit == "gb") 1024.0 * 1024.0 * 1024.0 else 1024.0 * 1024.0
        return (amount * multiplier).toLong()
    }

    fun parseLanguages(text: String): Set<String> {
        val matches = languageRegex.findAll(text.take(512)).map { m ->
            when (m.value.lowercase().replace(Regex("\\s+"), " ")) {
                "english", "eng" -> "en"
                "hindi", "hin" -> "hi"
                "bengali", "ben" -> "bn"
                "spanish", "spa" -> "es"
                "french", "fre", "fra" -> "fr"
                "german", "ger", "deu" -> "de"
                "japanese", "jpn" -> "ja"
                "korean", "kor" -> "ko"
                "italian", "ita" -> "it"
                "portuguese", "por" -> "pt"
                "dual audio" -> "dual"
                "multi" -> "multi"
                else -> m.value.lowercase()
            }
        }
        return matches.toSet()
    }

    /**
     * Deduplicates exact URL + required-header signatures while keeping signed query params intact.
     */
    fun deduplicate(sources: List<PlayableSource>): List<PlayableSource> {
        val byKey = LinkedHashMap<String, PlayableSource>()
        for (source in sources) {
            val headerSig = source.headers.entries
                .sortedBy { it.key.lowercase() }
                .joinToString("|") { "${it.key.lowercase()}=${it.value}" }
            val key = "${source.url}::${source.referer.orEmpty()}::$headerSig"
            val existing = byKey[key]
            if (existing == null || (source.label?.length ?: 0) > (existing.label?.length ?: 0)) {
                byKey[key] = source
            }
        }
        return byKey.values.toList()
    }

    fun filter(sources: List<PlayableSource>, filter: StreamFilter): List<PlayableSource> {
        val perProviderCount = mutableMapOf<String, Int>()
        return sources.filter { s ->
            if (filter.allowedProviders.isNotEmpty() && s.providerId !in filter.allowedProviders) return@filter false
            if (s.providerId in filter.blockedProviders) return@filter false
            if (filter.allowedResolutions.isNotEmpty() && s.quality !in filter.allowedResolutions) return@filter false
            if (s.quality != null && s.quality in filter.blockedResolutions) return@filter false
            if (filter.excludeCamOrTs && s.sourceType == "CAM") return@filter false
            if (filter.allowedCodecs.isNotEmpty() && s.codec !in filter.allowedCodecs) return@filter false
            if (s.codec != null && s.codec in filter.blockedCodecs) return@filter false
            if (filter.requireHdr && s.hdr == null) return@filter false
            if (filter.excludeHdr && s.hdr != null) return@filter false
            if (filter.preferredLanguages.isNotEmpty() &&
                s.audioLanguages.isNotEmpty() &&
                s.audioLanguages.none { it in filter.preferredLanguages }
            ) return@filter false
            if (filter.minSizeBytes != null && (s.fileSizeBytes == null || s.fileSizeBytes!! < filter.minSizeBytes!!)) {
                return@filter false
            }
            if (filter.maxSizeBytes != null && (s.fileSizeBytes == null || s.fileSizeBytes!! > filter.maxSizeBytes!!)) {
                return@filter false
            }
            val limit = filter.maxLinksPerProvider
            if (limit != null && limit > 0) {
                val count = perProviderCount.getOrDefault(s.providerId, 0)
                if (count >= limit) return@filter false
                perProviderCount[s.providerId] = count + 1
            }
            true
        }
    }

    fun sort(
        sources: List<PlayableSource>,
        mode: StreamSortMode,
        providerPriority: Map<String, Int> = emptyMap(),
        preferredLanguages: Set<String> = emptySet(),
    ): List<PlayableSource> {
        fun qualityRank(s: PlayableSource): Int = when (s.sourceType) {
            "REMUX" -> 6
            "BluRay" -> 5
            "WEB-DL" -> 4
            "WEBRip" -> 3
            "HDTV" -> 2
            "DVD" -> 1
            else -> 0
        }

        return when (mode) {
            StreamSortMode.HIGHEST_RESOLUTION -> sources.sortedByDescending { it.quality ?: 0 }
            StreamSortMode.PREFERRED_LANGUAGE -> sources.sortedWith(
                compareByDescending<PlayableSource> { s ->
                    s.audioLanguages.any { it in preferredLanguages }
                }.thenByDescending { it.quality ?: 0 },
            )
            StreamSortMode.HIGHEST_SOURCE_QUALITY -> sources.sortedWith(
                compareByDescending<PlayableSource> { qualityRank(it) }
                    .thenByDescending { it.quality ?: 0 },
            )
            StreamSortMode.SMALLEST_FILE -> sources.sortedBy { it.fileSizeBytes ?: Long.MAX_VALUE }
            StreamSortMode.LARGEST_FILE -> sources.sortedByDescending { it.fileSizeBytes ?: -1L }
            StreamSortMode.PROVIDER_PRIORITY -> sources.sortedBy { providerPriority[it.providerId] ?: 100 }
            StreamSortMode.FASTEST_PROVIDER -> sources.sortedBy { it.providerResponseMs ?: Long.MAX_VALUE }
            StreamSortMode.RECOMMENDED -> sources.sortedWith(
                compareByDescending<PlayableSource> { s ->
                    val resPts = (s.quality ?: 720) / 10
                    val qPts = qualityRank(s) * 15
                    val langPts = if (preferredLanguages.isNotEmpty() && s.audioLanguages.any { it in preferredLanguages }) 40 else 0
                    val hdrPts = if (s.hdr != null) 12 else 0
                    resPts + qPts + langPts + hdrPts
                }.thenBy { providerPriority[it.providerId] ?: 100 },
            )
        }
    }
}
