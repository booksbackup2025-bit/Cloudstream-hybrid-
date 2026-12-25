package app.nuvio.catalog.stremio

import app.nuvio.core.model.CatalogEpisode
import app.nuvio.core.model.CatalogItem
import app.nuvio.core.model.ContentType
import app.nuvio.core.model.StremioAddonExtra
import app.nuvio.core.model.StremioCatalogDefinition
import app.nuvio.core.model.StremioManifest
import app.nuvio.core.model.StremioResourceDeclaration
import org.json.JSONArray
import org.json.JSONObject

/**
 * Defensive org.json parser for Stremio manifests, catalogues, and metadata.
 * Deliberately ignores /stream and /subtitles endpoints.
 */
object StremioManifestParser {
    fun parseManifest(rawJson: String): StremioManifest {
        val root = JSONObject(rawJson)
        val resources = parseResources(root.optJSONArray("resources"))
        val types = readStringList(root.optJSONArray("types"))
        val idPrefixes = readStringList(root.optJSONArray("idPrefixes"))
        val catalogs = parseCatalogs(root.optJSONArray("catalogs"))

        return StremioManifest(
            id = root.optString("id").ifBlank { throw IllegalArgumentException("Manifest missing id") },
            name = root.optString("name").ifBlank { "Unnamed Addon" },
            version = root.optString("version").ifBlank { "0.0.0" },
            description = root.optString("description").takeIf { it.isNotBlank() },
            logo = root.optString("logo").takeIf { it.isNotBlank() },
            resources = resources,
            types = types,
            idPrefixes = idPrefixes,
            catalogs = catalogs,
        )
    }

    fun parseCatalogItems(rawJson: String, addonId: String): List<CatalogItem> {
        val root = JSONObject(rawJson)
        val metas = root.optJSONArray("metas") ?: return emptyList()
        val result = ArrayList<CatalogItem>(metas.length())
        for (i in 0 until metas.length()) {
            val meta = metas.optJSONObject(i) ?: continue
            parseMetaObject(meta, addonId)?.let(result::add)
        }
        return result
    }

    fun parseMetaDetail(rawJson: String, addonId: String): CatalogItem? {
        val root = JSONObject(rawJson)
        val meta = root.optJSONObject("meta") ?: return null
        return parseMetaObject(meta, addonId)
    }

    private fun parseMetaObject(meta: JSONObject, addonId: String): CatalogItem? {
        val id = meta.optString("id").trim()
        val name = meta.optString("name").trim()
        if (id.isEmpty() || name.isEmpty()) return null

        val type = ContentType.fromRaw(meta.optString("type"))
        val releaseInfo = meta.optString("releaseInfo").takeIf { it.isNotBlank() }
        val year = parseYear(meta.opt("year"), releaseInfo)
        val imdbId = when {
            id.startsWith("tt", ignoreCase = true) -> id.substringBefore(':')
            meta.optString("imdb_id").startsWith("tt") -> meta.optString("imdb_id")
            else -> null
        }
        val tmdbId = meta.optString("tmdb_id").takeIf { it.isNotBlank() }
            ?: if (id.startsWith("tmdb:")) id.removePrefix("tmdb:").substringBefore(':') else null

        val genres = readStringList(meta.optJSONArray("genres") ?: meta.optJSONArray("genre"))
        val cast = readStringList(meta.optJSONArray("cast"))
        val rating = meta.optString("imdbRating").toDoubleOrNull()
        val episodes = parseEpisodes(meta.optJSONArray("videos"))

        return CatalogItem(
            contentType = type,
            title = name,
            originalTitle = meta.optString("originalTitle").takeIf { it.isNotBlank() },
            year = year,
            synopsis = meta.optString("description").takeIf { it.isNotBlank() },
            posterUrl = meta.optString("poster").takeIf { it.isNotBlank() },
            backgroundUrl = meta.optString("background").takeIf { it.isNotBlank() },
            logoUrl = meta.optString("logo").takeIf { it.isNotBlank() },
            rating = rating,
            runtime = meta.optString("runtime").takeIf { it.isNotBlank() },
            genres = genres,
            cast = cast,
            imdbId = imdbId,
            tmdbId = tmdbId,
            providerItemId = id,
            sourceAddonId = addonId,
            seasonEpisodes = episodes,
        )
    }

    private fun parseResources(array: JSONArray?): List<StremioResourceDeclaration> {
        if (array == null) return emptyList()
        val list = mutableListOf<StremioResourceDeclaration>()
        for (i in 0 until array.length()) {
            when (val item = array.opt(i)) {
                is String -> list.add(StremioResourceDeclaration(name = item))
                is JSONObject -> {
                    val name = item.optString("name")
                    if (name.isNotBlank()) {
                        list.add(
                            StremioResourceDeclaration(
                                name = name,
                                types = readStringList(item.optJSONArray("types")),
                                idPrefixes = readStringList(item.optJSONArray("idPrefixes")),
                            ),
                        )
                    }
                }
            }
        }
        return list
    }

    private fun parseCatalogs(array: JSONArray?): List<StremioCatalogDefinition> {
        if (array == null) return emptyList()
        val list = mutableListOf<StremioCatalogDefinition>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val type = obj.optString("type").trim()
            val id = obj.optString("id").trim()
            if (type.isEmpty() || id.isEmpty()) continue
            val name = obj.optString("name").ifBlank { id }
            val extras = parseExtras(obj)
            list.add(StremioCatalogDefinition(type = type, id = id, name = name, extras = extras))
        }
        return list
    }

    private fun parseExtras(obj: JSONObject): List<StremioAddonExtra> {
        val extrasArray = obj.optJSONArray("extra")
        if (extrasArray != null) {
            val result = mutableListOf<StremioAddonExtra>()
            for (i in 0 until extrasArray.length()) {
                val e = extrasArray.optJSONObject(i) ?: continue
                val name = e.optString("name").trim()
                if (name.isEmpty()) continue
                result.add(
                    StremioAddonExtra(
                        name = name,
                        isRequired = e.optBoolean("isRequired", false),
                        options = readStringList(e.optJSONArray("options")),
                    ),
                )
            }
            return result
        }
        val required = readStringList(obj.optJSONArray("extraRequired")).toSet()
        return readStringList(obj.optJSONArray("extraSupported")).map { name ->
            StremioAddonExtra(name = name, isRequired = name in required)
        }
    }

    private fun parseEpisodes(videos: JSONArray?): List<CatalogEpisode> {
        if (videos == null) return emptyList()
        val result = ArrayList<CatalogEpisode>(videos.length())
        for (i in 0 until videos.length()) {
            val v = videos.optJSONObject(i) ?: continue
            val id = v.optString("id").trim()
            if (id.isEmpty()) continue
            val season = if (v.has("season") && !v.isNull("season")) v.optInt("season") else null
            val episode = when {
                v.has("episode") && !v.isNull("episode") -> v.optInt("episode")
                v.has("number") && !v.isNull("number") -> v.optInt("number")
                else -> null
            }
            result.add(
                CatalogEpisode(
                    id = id,
                    season = season,
                    episode = episode,
                    title = v.optString("title").ifBlank { v.optString("name") }.takeIf { it.isNotBlank() },
                    released = v.optString("released").takeIf { it.isNotBlank() },
                    thumbnail = v.optString("thumbnail").takeIf { it.isNotBlank() },
                    overview = v.optString("overview").ifBlank { v.optString("description") }.takeIf { it.isNotBlank() },
                ),
            )
        }
        return result
    }

    private fun readStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val value = array.optString(i).trim()
                if (value.isNotEmpty() && value != "null") add(value)
            }
        }
    }

    private fun parseYear(rawYear: Any?, releaseInfo: String?): Int? {
        when (rawYear) {
            is Number -> return rawYear.toInt().takeIf { it in 1888..2100 }
            is String -> rawYear.trim().take(4).toIntOrNull()?.takeIf { it in 1888..2100 }?.let { return it }
        }
        val match = Regex("""\b(19|20)\d{2}\b""").find(releaseInfo.orEmpty())
        return match?.value?.toIntOrNull()
    }
}
