package app.nuvio.backup

import org.json.JSONArray
import org.json.JSONObject

data class NuvioBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val includesSensitiveUrls: Boolean,
    val themeId: String,
    val shelfMode: String,
    val maxConcurrentProviders: Int,
    val addonUrls: List<String> = emptyList(),
    val repositoryUrls: List<String> = emptyList(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

/**
 * Schema-validated backup serializer separating preferences-only exports
 * from sensitive full backups containing addon/repository URLs.
 */
object BackupSerializer {
    fun encode(payload: NuvioBackupPayload): String {
        val root = JSONObject()
            .put("schemaVersion", payload.schemaVersion)
            .put("includesSensitiveUrls", payload.includesSensitiveUrls)
            .put("themeId", payload.themeId)
            .put("shelfMode", payload.shelfMode)
            .put("maxConcurrentProviders", payload.maxConcurrentProviders.coerceIn(1, 6))
        if (payload.includesSensitiveUrls) {
            root.put("addonUrls", JSONArray(payload.addonUrls))
            root.put("repositoryUrls", JSONArray(payload.repositoryUrls))
        }
        return root.toString(2)
    }

    fun decode(rawJson: String): Result<NuvioBackupPayload> = runCatching {
        val root = JSONObject(rawJson)
        val version = root.optInt("schemaVersion", -1)
        require(version == NuvioBackupPayload.CURRENT_SCHEMA_VERSION) {
            "Unsupported backup schema version: $version"
        }
        val sensitive = root.optBoolean("includesSensitiveUrls", false)
        val addons = readStrings(root.optJSONArray("addonUrls"))
        val repos = readStrings(root.optJSONArray("repositoryUrls"))
        NuvioBackupPayload(
            schemaVersion = version,
            includesSensitiveUrls = sensitive,
            themeId = root.optString("themeId", "dark"),
            shelfMode = root.optString("shelfMode", "rail"),
            maxConcurrentProviders = root.optInt("maxConcurrentProviders", 4).coerceIn(1, 6),
            addonUrls = if (sensitive) addons else emptyList(),
            repositoryUrls = if (sensitive) repos else emptyList(),
        )
    }

    private fun readStrings(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val s = array.optString(i).trim()
                if (s.isNotEmpty()) add(s)
            }
        }
    }
}
