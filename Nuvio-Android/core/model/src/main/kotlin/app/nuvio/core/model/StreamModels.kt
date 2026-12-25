package app.nuvio.core.model

data class PlayableSource(
    val id: String,
    val providerId: String,
    val providerName: String,
    val sourceName: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val referer: String? = null,
    val quality: Int? = null,
    val label: String? = null,
    val codec: String? = null,
    val hdr: String? = null,
    val sourceType: String? = null,
    val audioLanguages: Set<String> = emptySet(),
    val fileSizeBytes: Long? = null,
    val isExtractorResolved: Boolean = true,
    val receivedAtMs: Long = 0L,
    val providerResponseMs: Long? = null,
)

data class SubtitleTrack(
    val language: String,
    val url: String,
    val label: String? = null,
    val providerId: String,
    val headers: Map<String, String> = emptyMap(),
)

enum class StreamSortMode {
    RECOMMENDED,
    HIGHEST_RESOLUTION,
    PREFERRED_LANGUAGE,
    HIGHEST_SOURCE_QUALITY,
    SMALLEST_FILE,
    LARGEST_FILE,
    PROVIDER_PRIORITY,
    FASTEST_PROVIDER,
}

data class StreamFilter(
    val allowedResolutions: Set<Int> = emptySet(),
    val blockedResolutions: Set<Int> = emptySet(),
    val excludeCamOrTs: Boolean = false,
    val allowedCodecs: Set<String> = emptySet(),
    val blockedCodecs: Set<String> = emptySet(),
    val requireHdr: Boolean = false,
    val excludeHdr: Boolean = false,
    val preferredLanguages: Set<String> = emptySet(),
    val minSizeBytes: Long? = null,
    val maxSizeBytes: Long? = null,
    val allowedProviders: Set<String> = emptySet(),
    val blockedProviders: Set<String> = emptySet(),
    val maxLinksPerProvider: Int? = null,
)
