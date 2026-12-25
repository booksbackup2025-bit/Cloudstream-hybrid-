package app.nuvio.core.model

enum class ContentType {
    MOVIE,
    SERIES,
    ANIME,
    OTHER,
    ;

    companion object {
        fun fromRaw(raw: String?): ContentType = when (raw?.trim()?.lowercase()) {
            "movie", "film" -> MOVIE
            "series", "tv", "show" -> SERIES
            "anime" -> ANIME
            else -> OTHER
        }
    }
}

data class CatalogEpisode(
    val id: String,
    val season: Int?,
    val episode: Int?,
    val title: String?,
    val released: String?,
    val thumbnail: String? = null,
    val overview: String? = null,
)

data class CatalogItem(
    val contentType: ContentType,
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val synopsis: String? = null,
    val posterUrl: String? = null,
    val backgroundUrl: String? = null,
    val logoUrl: String? = null,
    val rating: Double? = null,
    val runtime: String? = null,
    val genres: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val imdbId: String? = null,
    val tmdbId: String? = null,
    val providerItemId: String,
    val sourceAddonId: String,
    val seasonEpisodes: List<CatalogEpisode> = emptyList(),
)

data class CatalogShelf(
    val key: String,
    val addonId: String,
    val addonName: String,
    val catalogId: String,
    val title: String,
    val type: ContentType,
    val items: List<CatalogItem>,
    val isStale: Boolean = false,
    val error: String? = null,
    val supportsPagination: Boolean = false,
    val nextSkip: Int = 0,
)

enum class CollectionTileShape {
    POSTER,
    SQUARE,
    LANDSCAPE,
}

data class PinnedCollection(
    val id: String,
    val title: String,
    val sourceLabel: String,
    val tileShape: CollectionTileShape = CollectionTileShape.POSTER,
    val items: List<CatalogItem> = emptyList(),
)

data class StremioAddonExtra(
    val name: String,
    val isRequired: Boolean = false,
    val options: List<String> = emptyList(),
)

data class StremioCatalogDefinition(
    val type: String,
    val id: String,
    val name: String,
    val extras: List<StremioAddonExtra> = emptyList(),
) {
    val supportsSearch: Boolean
        get() = extras.any { it.name.equals("search", ignoreCase = true) }

    val supportsSkip: Boolean
        get() = extras.any { it.name.equals("skip", ignoreCase = true) }
}

data class StremioResourceDeclaration(
    val name: String,
    val types: List<String> = emptyList(),
    val idPrefixes: List<String> = emptyList(),
)

data class StremioManifest(
    val id: String,
    val name: String,
    val version: String,
    val description: String? = null,
    val logo: String? = null,
    val resources: List<StremioResourceDeclaration> = emptyList(),
    val types: List<String> = emptyList(),
    val idPrefixes: List<String> = emptyList(),
    val catalogs: List<StremioCatalogDefinition> = emptyList(),
) {
    fun supportsCatalog(type: String? = null): Boolean = resources.any {
        it.name.equals("catalog", ignoreCase = true) &&
            (type == null || it.types.isEmpty() || it.types.any { t -> t.equals(type, ignoreCase = true) })
    } || catalogs.isNotEmpty()

    fun supportsMeta(type: String? = null): Boolean = resources.any {
        it.name.equals("meta", ignoreCase = true) &&
            (type == null || it.types.isEmpty() || it.types.any { t -> t.equals(type, ignoreCase = true) })
    }
}
