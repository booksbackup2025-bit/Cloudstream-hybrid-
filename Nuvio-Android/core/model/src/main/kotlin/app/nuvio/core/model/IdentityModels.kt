package app.nuvio.core.model

data class ContentIdentity(
    val type: ContentType,
    val canonicalTitle: String,
    val originalTitle: String? = null,
    val alternateTitles: Set<String> = emptySet(),
    val year: Int? = null,
    val imdbId: String? = null,
    val tmdbId: String? = null,
    val originAddonId: String,
    val originItemId: String,
    val season: Int? = null,
    val episode: Int? = null,
    val episodeTitle: String? = null,
) {
    val stableKey: String
        get() = buildString {
            append(type.name)
            append(':')
            when {
                !imdbId.isNullOrBlank() -> append("imdb:${imdbId.lowercase()}")
                !tmdbId.isNullOrBlank() -> append("tmdb:$tmdbId")
                else -> append("${originAddonId}:${originItemId}")
            }
            if (season != null || episode != null) {
                append(":s${season ?: 0}e${episode ?: 0}")
            }
        }
}

data class ProviderCandidate(
    val providerId: String,
    val providerItemUrl: String,
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val contentType: ContentType? = null,
    val imdbId: String? = null,
    val tmdbId: String? = null,
    val posterUrl: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val episodeTitle: String? = null,
)

enum class MatchDecision {
    AUTO_ACCEPT,
    MANUAL_CONFIRMATION_REQUIRED,
    REJECT,
}

data class MatchResult(
    val candidate: ProviderCandidate,
    val score: Int,
    val decision: MatchDecision,
    val matchedFields: List<String>,
    val mismatches: List<String>,
    val reason: String,
)
