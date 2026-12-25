package app.nuvio.resolver

import app.nuvio.cloudstream.runtime.CloudStreamRuntimeFacade
import app.nuvio.cloudstream.runtime.RuntimeOutcome
import app.nuvio.core.model.ContentIdentity
import app.nuvio.core.model.MatchDecision
import app.nuvio.core.model.MatchResult
import app.nuvio.core.model.PlayableSource
import app.nuvio.core.model.ProviderErrorCategory
import app.nuvio.core.model.ProviderSearchConfig
import app.nuvio.core.model.SearchMode
import app.nuvio.core.model.SubtitleTrack
import app.nuvio.identity.CandidateScorer
import app.nuvio.streams.StreamLogic
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

data class ProviderDiagnostic(
    val providerId: String,
    val providerName: String,
    val searchMode: SearchMode,
    val durationMs: Long,
    val candidateCount: Int,
    val streamCount: Int,
    val errorCategory: ProviderErrorCategory? = null,
    val message: String? = null,
)

data class ResolverState(
    val sources: List<PlayableSource> = emptyList(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val pendingConfirmations: List<MatchResult> = emptyList(),
    val diagnostics: List<ProviderDiagnostic> = emptyList(),
    val firstSourceElapsedMs: Long? = null,
    val totalElapsedMs: Long? = null,
    val firstBatchReady: Boolean = false,
    val allFinished: Boolean = false,
)

/**
 * Bounded concurrent stream resolver with progressive first-source emission
 * and strict candidate validation. Never uses Stremio /stream endpoints.
 */
class StreamResolver(
    private val runtime: CloudStreamRuntimeFacade,
    private val maxConcurrentProviders: Int = 4,
    private val firstBatchGraceMs: Long = 400L,
    private val firstBatchMaxWaitMs: Long = 1_800L,
) {
    fun resolve(
        identity: ContentIdentity,
        configs: Map<String, ProviderSearchConfig> = emptyMap(),
    ): Flow<ResolverState> = channelFlow {
        val startedAt = System.currentTimeMillis()
        val providers = runtime.installedProviders()
            .filter { p ->
                val cfg = configs[p.providerId]
                (cfg?.enabled ?: p.enabled) &&
                    (p.supportedTypes.isEmpty() || identity.type in p.supportedTypes)
            }
            .sortedBy { configs[it.providerId]?.priority ?: it.priority }

        if (providers.isEmpty()) {
            send(
                ResolverState(
                    allFinished = true,
                    firstBatchReady = true,
                    totalElapsedMs = System.currentTimeMillis() - startedAt,
                ),
            )
            return@channelFlow
        }

        val semaphore = Semaphore(maxConcurrentProviders.coerceIn(1, 6))
        val mutex = Mutex()
        val collectedSources = mutableListOf<PlayableSource>()
        val collectedSubtitles = mutableListOf<SubtitleTrack>()
        val confirmations = mutableListOf<MatchResult>()
        val diagnostics = mutableListOf<ProviderDiagnostic>()
        var firstSourceAt: Long? = null

        coroutineScope {
            val supervisor = SupervisorJob(coroutineContext[kotlinx.coroutines.Job])
            val jobs = providers.map { provider ->
                launch(supervisor) {
                    val cfg = configs[provider.providerId] ?: ProviderSearchConfig(provider.providerId)
                    val pStart = System.currentTimeMillis()
                    semaphore.withPermit {
                        val query = buildQuery(identity, cfg)
                        val outcome = withTimeoutOrNull(cfg.timeoutMs.coerceIn(8_000L, 30_000L)) {
                            val searchOutcome = runtime.search(provider.providerId, query)
                            when (searchOutcome) {
                                is RuntimeOutcome.Failure -> Triple(0, 0, searchOutcome.category to searchOutcome.message)
                                is RuntimeOutcome.Success -> {
                                    val evaluated = CandidateScorer.evaluateBatch(identity, searchOutcome.value)
                                    val autoAccepted = evaluated.firstOrNull { it.decision == MatchDecision.AUTO_ACCEPT }
                                    if (autoAccepted == null) {
                                        val manual = evaluated.filter { it.decision == MatchDecision.MANUAL_CONFIRMATION_REQUIRED }
                                        mutex.withLock { confirmations.addAll(manual) }
                                        Triple(
                                            evaluated.size,
                                            0,
                                            if (manual.isEmpty()) {
                                                ProviderErrorCategory.NO_SEARCH_RESULTS to "No safe match passed validation"
                                            } else {
                                                null to "Manual confirmation required"
                                            },
                                        )
                                    } else {
                                        when (val loadRes = runtime.load(provider.providerId, autoAccepted.candidate.providerItemUrl)) {
                                            is RuntimeOutcome.Failure -> Triple(evaluated.size, 0, loadRes.category to loadRes.message)
                                            is RuntimeOutcome.Success -> {
                                                var count = 0
                                                val linksOutcome = runtime.loadLinks(
                                                    providerId = provider.providerId,
                                                    loadData = loadRes.value,
                                                    onLink = { raw ->
                                                        val enriched = StreamLogic.enrich(
                                                            raw.copy(
                                                                receivedAtMs = System.currentTimeMillis(),
                                                                providerResponseMs = System.currentTimeMillis() - pStart,
                                                            ),
                                                        )
                                                        count++
                                                        mutex.withLock {
                                                            collectedSources.add(enriched)
                                                            if (firstSourceAt == null) {
                                                                firstSourceAt = System.currentTimeMillis() - startedAt
                                                            }
                                                        }
                                                    },
                                                    onSubtitle = { sub ->
                                                        mutex.withLock { collectedSubtitles.add(sub) }
                                                    },
                                                )
                                                when (linksOutcome) {
                                                    is RuntimeOutcome.Failure -> Triple(evaluated.size, count, linksOutcome.category to linksOutcome.message)
                                                    is RuntimeOutcome.Success -> Triple(evaluated.size, count, null to null)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val elapsed = System.currentTimeMillis() - pStart
                        mutex.withLock {
                            if (outcome == null) {
                                diagnostics.add(
                                    ProviderDiagnostic(
                                        providerId = provider.providerId,
                                        providerName = provider.displayName,
                                        searchMode = cfg.searchMode,
                                        durationMs = elapsed,
                                        candidateCount = 0,
                                        streamCount = 0,
                                        errorCategory = ProviderErrorCategory.RESOLVE_TIMEOUT,
                                        message = "Timed out after ${cfg.timeoutMs}ms",
                                    ),
                                )
                            } else {
                                diagnostics.add(
                                    ProviderDiagnostic(
                                        providerId = provider.providerId,
                                        providerName = provider.displayName,
                                        searchMode = cfg.searchMode,
                                        durationMs = elapsed,
                                        candidateCount = outcome.first,
                                        streamCount = outcome.second,
                                        errorCategory = outcome.third.first,
                                        message = outcome.third.second,
                                    ),
                                )
                            }
                            val elapsedTotal = System.currentTimeMillis() - startedAt
                            val batchReady = firstSourceAt != null &&
                                (elapsedTotal - firstSourceAt!! >= firstBatchGraceMs || elapsedTotal >= firstBatchMaxWaitMs)
                            trySend(
                                ResolverState(
                                    sources = StreamLogic.deduplicate(collectedSources.toList()),
                                    subtitles = collectedSubtitles.toList(),
                                    pendingConfirmations = confirmations.toList(),
                                    diagnostics = diagnostics.toList(),
                                    firstSourceElapsedMs = firstSourceAt,
                                    totalElapsedMs = elapsedTotal,
                                    firstBatchReady = batchReady,
                                    allFinished = false,
                                ),
                            )
                        }
                    }
                }
            }
            jobs.forEach { it.join() }
            supervisor.complete()
        }

        send(
            ResolverState(
                sources = StreamLogic.deduplicate(collectedSources.toList()),
                subtitles = collectedSubtitles.toList(),
                pendingConfirmations = confirmations.toList(),
                diagnostics = diagnostics.toList(),
                firstSourceElapsedMs = firstSourceAt,
                totalElapsedMs = System.currentTimeMillis() - startedAt,
                firstBatchReady = true,
                allFinished = true,
            ),
        )
    }

    private fun buildQuery(identity: ContentIdentity, config: ProviderSearchConfig): String = when (config.searchMode) {
        SearchMode.IMDB_ID -> identity.imdbId ?: identity.canonicalTitle
        SearchMode.TMDB_ID -> identity.tmdbId ?: identity.canonicalTitle
        SearchMode.TITLE_ONLY -> identity.canonicalTitle
        SearchMode.CUSTOM -> config.customTemplate
            ?.replace("{title}", identity.canonicalTitle)
            ?.replace("{year}", identity.year?.toString().orEmpty())
            ?.replace("{imdb}", identity.imdbId.orEmpty())
            ?.replace("{tmdb}", identity.tmdbId.orEmpty())
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: identity.canonicalTitle
        SearchMode.TITLE_YEAR -> listOfNotNull(identity.canonicalTitle, identity.year?.toString()).joinToString(" ")
    }
}
