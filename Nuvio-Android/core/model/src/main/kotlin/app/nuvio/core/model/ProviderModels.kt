package app.nuvio.core.model

enum class SearchMode {
    TITLE_YEAR,
    TITLE_ONLY,
    IMDB_ID,
    TMDB_ID,
    CUSTOM,
}

enum class ProviderErrorCategory {
    NOT_INSTALLED,
    PLUGIN_LOAD_FAILED,
    API_INCOMPATIBLE,
    PROVIDER_DISABLED,
    NO_SEARCH_RESULTS,
    LOAD_FAILED,
    NO_STREAMS,
    RESOLVE_TIMEOUT,
    NETWORK_ERROR,
    UNKNOWN_ERROR,
}

data class ProviderSearchConfig(
    val providerId: String,
    val searchMode: SearchMode = SearchMode.TITLE_YEAR,
    val customTemplate: String? = null,
    val enabled: Boolean = true,
    val timeoutMs: Long = 15_000L,
    val priority: Int = 100,
)

data class InstalledProviderInfo(
    val providerId: String,
    val displayName: String,
    val pluginInternalName: String,
    val pluginVersion: Int,
    val mainUrlDomain: String?,
    val language: String?,
    val supportedTypes: Set<ContentType>,
    val hasMainPage: Boolean,
    val hasQuickSearch: Boolean,
    val enabled: Boolean,
    val priority: Int,
)

data class RepositoryManifest(
    val name: String,
    val description: String?,
    val iconUrl: String?,
    val manifestVersion: Int,
    val pluginLists: List<String>,
)

enum class PluginStatus(val code: Int) {
    DOWN(0),
    OK(1),
    SLOW(2),
    BETA_ONLY(3),
    UNKNOWN(-1),
    ;

    companion object {
        fun fromCode(code: Int?): PluginStatus =
            entries.firstOrNull { it.code == code } ?: UNKNOWN
    }
}

enum class HashVerificationState {
    VERIFIED,
    MISMATCH,
    MISSING_HASH,
}

data class ExtensionPackage(
    val internalName: String,
    val name: String,
    val version: Int,
    val apiVersion: Int?,
    val url: String,
    val repositoryUrl: String,
    val authors: List<String>,
    val description: String?,
    val language: String?,
    val tvTypes: List<String>,
    val iconUrl: String?,
    val fileSize: Long?,
    val fileHash: String?,
    val status: PluginStatus,
) {
    val stableId: String get() = "${repositoryUrl.lowercase()}::$internalName"
}
