package app.nuvio.cloudstream.runtime

import app.nuvio.core.common.SafeUrlValidator
import app.nuvio.core.model.ExtensionPackage
import app.nuvio.core.model.PluginStatus
import app.nuvio.core.model.RepositoryManifest
import app.nuvio.data.network.SafeHttpClient
import org.json.JSONArray
import org.json.JSONObject

/**
 * Fetches and parses real CloudStream `repo.json` manifests and `plugins.json` indexes.
 */
class CloudStreamRepositoryManager(
    private val http: SafeHttpClient,
) {
    suspend fun fetchRepository(repoUrl: String): RepositoryRefreshResult {
        val check = SafeUrlValidator.validateRemoteUrl(repoUrl, allowHttp = false)
        if (!check.isValid) {
            return RepositoryRefreshResult(null, emptyList(), error = check.reason ?: "Invalid repository URL")
        }

        val manifestResp = http.getString(check.normalizedUrl!!, ttlMs = 15 * 60 * 1000L, allowStaleOnFailure = true)
        val manifestBody = manifestResp.getOrElse {
            return RepositoryRefreshResult(null, emptyList(), error = "Repository fetch failed: ${it.message}")
        }.body

        val manifest = runCatching { parseRepoManifest(manifestBody) }.getOrElse {
            return RepositoryRefreshResult(null, emptyList(), error = "Malformed repo.json: ${it.message}")
        }

        val merged = LinkedHashMap<String, ExtensionPackage>()
        val errors = mutableListOf<String>()

        for (listUrl in manifest.pluginLists) {
            val listCheck = SafeUrlValidator.validateRemoteUrl(listUrl, allowHttp = false)
            if (!listCheck.isValid) {
                errors.add("Blocked plugin list URL")
                continue
            }
            val listResp = http.getString(listCheck.normalizedUrl!!, ttlMs = 15 * 60 * 1000L, allowStaleOnFailure = true)
            listResp.fold(
                onSuccess = { cached ->
                    runCatching { parsePluginList(cached.body, check.normalizedUrl!!) }
                        .onSuccess { list -> list.forEach { merged[it.stableId] = it } }
                        .onFailure { errors.add("Malformed plugin list: ${it.message}") }
                },
                onFailure = { errors.add("Plugin list fetch failed: ${it.message}") },
            )
        }

        return RepositoryRefreshResult(
            manifest = manifest,
            extensions = merged.values.toList(),
            error = errors.takeIf { it.isNotEmpty() }?.joinToString("; "),
        )
    }

    fun parseRepoManifest(rawJson: String): RepositoryManifest {
        val root = JSONObject(rawJson)
        val listArray = root.optJSONArray("pluginLists") ?: JSONArray()
        val lists = buildList {
            for (i in 0 until listArray.length()) {
                val url = listArray.optString(i).trim()
                if (url.isNotEmpty()) add(url)
            }
        }
        return RepositoryManifest(
            name = root.optString("name").ifBlank { "Unnamed Repository" },
            description = root.optString("description").takeIf { it.isNotBlank() },
            iconUrl = root.optString("iconUrl").takeIf { it.isNotBlank() },
            manifestVersion = root.optInt("manifestVersion", 1),
            pluginLists = lists,
        )
    }

    fun parsePluginList(rawJson: String, repoOrigin: String): List<ExtensionPackage> {
        val array = JSONArray(rawJson)
        val out = ArrayList<ExtensionPackage>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val url = obj.optString("url").trim()
            val internalName = obj.optString("internalName").trim().ifEmpty { obj.optString("name").trim() }
            if (url.isEmpty() || internalName.isEmpty()) continue
            val authorsArr = obj.optJSONArray("authors")
            val authors = if (authorsArr != null) {
                (0 until authorsArr.length()).mapNotNull { idx ->
                    authorsArr.optString(idx).trim().takeIf { it.isNotEmpty() }
                }
            } else emptyList()
            val tvTypesArr = obj.optJSONArray("tvTypes")
            val tvTypes = if (tvTypesArr != null) {
                (0 until tvTypesArr.length()).mapNotNull { idx ->
                    tvTypesArr.optString(idx).trim().takeIf { it.isNotEmpty() }
                }
            } else emptyList()
            out.add(
                ExtensionPackage(
                    internalName = internalName,
                    name = obj.optString("name").ifBlank { internalName },
                    version = obj.optInt("version", 0),
                    apiVersion = if (obj.has("apiVersion")) obj.optInt("apiVersion") else null,
                    url = url,
                    repositoryUrl = obj.optString("repositoryUrl").ifBlank { repoOrigin },
                    authors = authors,
                    description = obj.optString("description").takeIf { it.isNotBlank() },
                    language = obj.optString("language").takeIf { it.isNotBlank() },
                    tvTypes = tvTypes,
                    iconUrl = obj.optString("iconUrl").takeIf { it.isNotBlank() },
                    fileSize = if (obj.has("fileSize")) obj.optLong("fileSize") else null,
                    fileHash = obj.optString("fileHash").takeIf { it.isNotBlank() },
                    status = PluginStatus.fromCode(if (obj.has("status")) obj.optInt("status") else null),
                ),
            )
        }
        return out
    }
}
