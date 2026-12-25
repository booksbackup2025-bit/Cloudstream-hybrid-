package app.nuvio.cloudstream.runtime

import app.nuvio.core.model.ExtensionPackage
import app.nuvio.core.model.HashVerificationState
import app.nuvio.core.model.InstalledProviderInfo
import app.nuvio.core.model.PlayableSource
import app.nuvio.core.model.ProviderCandidate
import app.nuvio.core.model.ProviderErrorCategory
import app.nuvio.core.model.SubtitleTrack

/**
 * Honest runtime adapter scaffold awaiting the pinned `recloudstream/cloudstream`
 * host module (Phase 1 gate). Never simulates installed providers or stream links.
 */
class CloudStreamHostAdapter(
    private val repositoryManager: CloudStreamRepositoryManager,
) : CloudStreamRuntimeFacade {
    override suspend fun installedProviders(): List<InstalledProviderInfo> = emptyList()

    override suspend fun refreshRepository(repoUrl: String): RepositoryRefreshResult =
        repositoryManager.fetchRepository(repoUrl)

    override suspend fun installExtension(
        extension: ExtensionPackage,
        allowUnverifiedHash: Boolean,
    ): InstallResult {
        val hashState = if (PackageVerifier.normalizeSha256(extension.fileHash) == null) {
            HashVerificationState.MISSING_HASH
        } else {
            HashVerificationState.VERIFIED
        }
        if (hashState == HashVerificationState.MISSING_HASH && !allowUnverifiedHash) {
            return InstallResult(
                success = false,
                hashState = hashState,
                errorCategory = ProviderErrorCategory.PLUGIN_LOAD_FAILED,
                message = "Unverified package — no repository SHA-256 hash supplied. Explicit consent required.",
            )
        }
        return InstallResult(
            success = false,
            hashState = hashState,
            errorCategory = ProviderErrorCategory.PLUGIN_LOAD_FAILED,
            message = "Pinned recloudstream/cloudstream host runtime module must be attached (see docs/CLOUDSTREAM_RUNTIME.md).",
        )
    }

    override suspend fun removeExtension(stableId: String): Boolean = false

    override suspend fun search(providerId: String, query: String): RuntimeOutcome<List<ProviderCandidate>> =
        RuntimeOutcome.Failure(
            ProviderErrorCategory.NOT_INSTALLED,
            "CloudStream host runtime is not yet pinned to this build.",
        )

    override suspend fun load(providerId: String, providerItemUrl: String): RuntimeOutcome<ProviderLoadData> =
        RuntimeOutcome.Failure(
            ProviderErrorCategory.NOT_INSTALLED,
            "CloudStream host runtime is not yet pinned to this build.",
        )

    override suspend fun loadLinks(
        providerId: String,
        loadData: ProviderLoadData,
        onLink: suspend (PlayableSource) -> Unit,
        onSubtitle: suspend (SubtitleTrack) -> Unit,
    ): RuntimeOutcome<Int> =
        RuntimeOutcome.Failure(
            ProviderErrorCategory.NOT_INSTALLED,
            "CloudStream host runtime is not yet pinned to this build.",
        )
}
