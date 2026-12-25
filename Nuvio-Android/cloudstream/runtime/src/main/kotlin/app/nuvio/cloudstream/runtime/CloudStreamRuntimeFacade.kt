package app.nuvio.cloudstream.runtime

import app.nuvio.core.model.ExtensionPackage
import app.nuvio.core.model.HashVerificationState
import app.nuvio.core.model.InstalledProviderInfo
import app.nuvio.core.model.PlayableSource
import app.nuvio.core.model.ProviderCandidate
import app.nuvio.core.model.ProviderErrorCategory
import app.nuvio.core.model.RepositoryManifest
import app.nuvio.core.model.SubtitleTrack

data class RepositoryRefreshResult(
    val manifest: RepositoryManifest?,
    val extensions: List<ExtensionPackage>,
    val error: String? = null,
)

data class InstallResult(
    val success: Boolean,
    val hashState: HashVerificationState,
    val registeredProviders: List<InstalledProviderInfo> = emptyList(),
    val errorCategory: ProviderErrorCategory? = null,
    val message: String,
)

data class ProviderLoadData(
    val providerItemUrl: String,
    val episodeData: String? = null,
    val isMovie: Boolean = true,
)

sealed class RuntimeOutcome<out T> {
    data class Success<T>(val value: T) : RuntimeOutcome<T>()
    data class Failure(
        val category: ProviderErrorCategory,
        val message: String,
    ) : RuntimeOutcome<Nothing>()
}

/**
 * Boundary facade separating Nuvio UI/resolver code from the pinned CloudStream
 * host runtime (recloudstream/cloudstream PluginManager / MainAPI / APIHolder).
 */
interface CloudStreamRuntimeFacade {
    suspend fun installedProviders(): List<InstalledProviderInfo>
    suspend fun refreshRepository(repoUrl: String): RepositoryRefreshResult
    suspend fun installExtension(extension: ExtensionPackage, allowUnverifiedHash: Boolean): InstallResult
    suspend fun removeExtension(stableId: String): Boolean
    suspend fun search(providerId: String, query: String): RuntimeOutcome<List<ProviderCandidate>>
    suspend fun load(providerId: String, providerItemUrl: String): RuntimeOutcome<ProviderLoadData>
    suspend fun loadLinks(
        providerId: String,
        loadData: ProviderLoadData,
        onLink: suspend (PlayableSource) -> Unit,
        onSubtitle: suspend (SubtitleTrack) -> Unit,
    ): RuntimeOutcome<Int>
}
