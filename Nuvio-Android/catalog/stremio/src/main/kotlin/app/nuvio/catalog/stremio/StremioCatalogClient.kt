package app.nuvio.catalog.stremio

import app.nuvio.core.model.CatalogItem
import app.nuvio.core.model.StremioManifest
import app.nuvio.data.network.SafeHttpClient
import java.net.URLEncoder

data class StremioResult<T>(
    val data: T,
    val isStale: Boolean,
)

/**
 * Stremio universal catalogue & metadata client.
 *
 * Non-negotiable contract: this client ONLY calls /manifest.json, /catalog/...,
 * and /meta/.... It never requests /stream or /subtitles endpoints.
 */
class StremioCatalogClient(
    private val http: SafeHttpClient,
) {
    companion object {
        const val MANIFEST_TTL_MS = 60 * 60 * 1000L
        const val CATALOG_TTL_MS = 15 * 60 * 1000L
        const val META_TTL_MS = 60 * 60 * 1000L
    }

    suspend fun fetchManifest(manifestUrl: String): Result<StremioResult<StremioManifest>> {
        val norm = StremioAddonNormalizer.normalizeManifestUrl(manifestUrl)
        if (!norm.isValid) return Result.failure(IllegalArgumentException(norm.reason ?: "Invalid manifest URL"))
        return http.getString(
            url = norm.normalizedUrl!!,
            ttlMs = MANIFEST_TTL_MS,
            allowStaleOnFailure = true,
        ).mapCatching { cached ->
            StremioResult(StremioManifestParser.parseManifest(cached.body), cached.isStale)
        }
    }

    suspend fun fetchCatalog(
        manifestUrl: String,
        manifest: StremioManifest,
        type: String,
        catalogId: String,
        searchQuery: String? = null,
        skip: Int = 0,
    ): Result<StremioResult<List<CatalogItem>>> {
        val base = StremioAddonNormalizer.baseUrlFromManifest(manifestUrl)
        val encodedType = encodeSegment(type)
        val encodedId = encodeSegment(catalogId)
        val extraParts = buildList {
            if (!searchQuery.isNullOrBlank()) {
                add("search=${URLEncoder.encode(searchQuery.trim(), Charsets.UTF_8.name())}")
            }
            if (skip > 0) {
                add("skip=$skip")
            }
        }
        val url = if (extraParts.isEmpty()) {
            "$base/catalog/$encodedType/$encodedId.json"
        } else {
            "$base/catalog/$encodedType/$encodedId/${extraParts.joinToString("&")}.json"
        }

        val isActiveSearch = !searchQuery.isNullOrBlank()
        return http.getString(
            url = url,
            ttlMs = if (isActiveSearch) 0L else CATALOG_TTL_MS,
            allowStaleOnFailure = !isActiveSearch,
        ).mapCatching { cached ->
            StremioResult(
                data = StremioManifestParser.parseCatalogItems(cached.body, manifest.id),
                isStale = cached.isStale,
            )
        }
    }

    suspend fun fetchMeta(
        manifestUrl: String,
        manifest: StremioManifest,
        type: String,
        itemId: String,
    ): Result<StremioResult<CatalogItem>> {
        if (!manifest.supportsMeta(type)) {
            return Result.failure(IllegalStateException("Addon ${manifest.name} does not advertise meta for $type"))
        }
        val base = StremioAddonNormalizer.baseUrlFromManifest(manifestUrl)
        val url = "$base/meta/${encodeSegment(type)}/${encodeSegment(itemId)}.json"
        return http.getString(
            url = url,
            ttlMs = META_TTL_MS,
            allowStaleOnFailure = true,
        ).mapCatching { cached ->
            val parsed = StremioManifestParser.parseMetaDetail(cached.body, manifest.id)
                ?: throw IllegalStateException("Metadata payload missing item")
            StremioResult(parsed, cached.isStale)
        }
    }

    private fun encodeSegment(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")
}
