package app.nuvio.identity

import app.nuvio.core.model.ContentIdentity
import app.nuvio.core.model.ContentType
import app.nuvio.core.model.MatchDecision
import app.nuvio.core.model.MatchResult
import app.nuvio.core.model.ProviderCandidate
import kotlin.math.abs

/**
 * Transparent, conservative candidate scorer implementing Section 6.3:
 * - Title / original-title similarity: 45 pts
 * - Exact year: 25 pts
 * - Exact media type: 20 pts
 * - Additional metadata agreement: 10 pts
 */
object CandidateScorer {
    const val AUTO_ACCEPT_MIN_SCORE = 92
    const val MANUAL_REVIEW_MIN_SCORE = 60
    const val MIN_LEAD_MARGIN = 15

    fun scoreCandidate(identity: ContentIdentity, candidate: ProviderCandidate): MatchResult {
        val matched = mutableListOf<String>()
        val mismatches = mutableListOf<String>()

        // Exact external ID shortcut (still checks media type!).
        val typeMatches = candidate.contentType == null ||
            identity.type == ContentType.OTHER ||
            candidate.contentType == identity.type

        if (!typeMatches) {
            return MatchResult(
                candidate = candidate,
                score = 0,
                decision = MatchDecision.REJECT,
                matchedFields = emptyList(),
                mismatches = listOf("Media type mismatch (${identity.type} vs ${candidate.contentType})"),
                reason = "Rejected: media type mismatch",
            )
        }

        val exactImdb = !identity.imdbId.isNullOrBlank() &&
            !candidate.imdbId.isNullOrBlank() &&
            identity.imdbId.equals(candidate.imdbId, ignoreCase = true)
        val exactTmdb = !identity.tmdbId.isNullOrBlank() &&
            !candidate.tmdbId.isNullOrBlank() &&
            identity.tmdbId == candidate.tmdbId

        if ((exactImdb || exactTmdb) && candidate.contentType == identity.type) {
            val idField = if (exactImdb) "Exact IMDb ID" else "Exact TMDB ID"
            val episodeOk = validateEpisode(identity, candidate, matched, mismatches)
            return if (episodeOk) {
                MatchResult(
                    candidate = candidate,
                    score = 100,
                    decision = MatchDecision.AUTO_ACCEPT,
                    matchedFields = listOf(idField, "Exact media type") + matched,
                    mismatches = mismatches,
                    reason = "Auto-accepted on verified external ID and media type",
                )
            } else {
                MatchResult(
                    candidate = candidate,
                    score = 0,
                    decision = MatchDecision.REJECT,
                    matchedFields = listOf(idField),
                    mismatches = mismatches,
                    reason = "Rejected: TV season/episode mismatch",
                )
            }
        }

        // Hard year check when both years are known.
        if (identity.year != null && candidate.year != null) {
            val diff = abs(identity.year - candidate.year)
            if (diff > 1) {
                return MatchResult(
                    candidate = candidate,
                    score = 0,
                    decision = MatchDecision.REJECT,
                    matchedFields = emptyList(),
                    mismatches = listOf("Year mismatch (${identity.year} vs ${candidate.year})"),
                    reason = "Rejected: year differs by more than 1 year",
                )
            }
        }

        // Hard TV episode check when candidate explicitly declares season/episode.
        if (!validateEpisode(identity, candidate, matched, mismatches)) {
            return MatchResult(
                candidate = candidate,
                score = 0,
                decision = MatchDecision.REJECT,
                matchedFields = emptyList(),
                mismatches = mismatches,
                reason = "Rejected: TV season/episode mismatch",
            )
        }

        var score = 0

        // 1. Title similarity (45 pts)
        val titleSet = buildSet {
            add(identity.canonicalTitle)
            identity.originalTitle?.let(this::add)
            addAll(identity.alternateTitles)
        }
        val candidateTitles = buildSet {
            add(candidate.title)
            candidate.originalTitle?.let(this::add)
        }
        val bestTitleSim = titleSet.maxOf { ref ->
            candidateTitles.maxOf { cand -> titleSimilarity(ref, cand) }
        }
        val titlePts = (bestTitleSim * 45.0).toInt()
        score += titlePts
        if (bestTitleSim >= 0.92) {
            matched.add("Title match")
        } else if (bestTitleSim < 0.65) {
            mismatches.add("Weak title similarity")
        }

        // 2. Year (25 pts)
        var missingCriticalData = false
        when {
            identity.year != null && candidate.year != null && identity.year == candidate.year -> {
                score += 25
                matched.add("Exact year (${identity.year})")
            }
            identity.year != null && candidate.year != null && abs(identity.year - candidate.year) == 1 -> {
                score += 18
                matched.add("Adjacent release year (${candidate.year})")
            }
            else -> {
                missingCriticalData = true
                mismatches.add("Year unavailable")
            }
        }

        // 3. Media type (20 pts)
        if (candidate.contentType != null && candidate.contentType == identity.type) {
            score += 20
            matched.add("Media type (${identity.type})")
        } else {
            missingCriticalData = true
            mismatches.add("Media type unavailable")
        }

        // 4. Extra metadata agreement (10 pts)
        if (exactImdb || exactTmdb) {
            score += 10
        } else if (!identity.episodeTitle.isNullOrBlank() &&
            !candidate.episodeTitle.isNullOrBlank() &&
            titleSimilarity(identity.episodeTitle, candidate.episodeTitle) >= 0.85
        ) {
            score += 10
            matched.add("Episode title match")
        }

        val finalScore = score.coerceIn(0, 100)
        val decision = when {
            finalScore < MANUAL_REVIEW_MIN_SCORE -> MatchDecision.REJECT
            finalScore >= AUTO_ACCEPT_MIN_SCORE && !missingCriticalData -> MatchDecision.AUTO_ACCEPT
            else -> MatchDecision.MANUAL_CONFIRMATION_REQUIRED
        }
        val reason = when {
            decision == MatchDecision.REJECT -> "Score $finalScore/100 below safety threshold ($MANUAL_REVIEW_MIN_SCORE)"
            decision == MatchDecision.AUTO_ACCEPT -> "High-confidence match ($finalScore/100) with critical fields verified"
            missingCriticalData -> "Missing critical metadata — downgraded to manual confirmation ($finalScore/100)"
            else -> "Ambiguous match ($finalScore/100) — user confirmation required"
        }

        return MatchResult(
            candidate = candidate,
            score = finalScore,
            decision = decision,
            matchedFields = matched,
            mismatches = mismatches,
            reason = reason,
        )
    }

    /**
     * Evaluates a batch of provider candidates and enforces the 15-point lead margin.
     */
    fun evaluateBatch(identity: ContentIdentity, candidates: List<ProviderCandidate>): List<MatchResult> {
        val ranked = candidates
            .map { scoreCandidate(identity, it) }
            .sortedByDescending { it.score }

        if (ranked.size >= 2 && ranked[0].decision == MatchDecision.AUTO_ACCEPT) {
            val runnerUp = ranked[1]
            if (runnerUp.decision != MatchDecision.REJECT &&
                ranked[0].score - runnerUp.score < MIN_LEAD_MARGIN
            ) {
                return ranked.mapIndexed { idx, item ->
                    if (idx == 0) {
                        item.copy(
                            decision = MatchDecision.MANUAL_CONFIRMATION_REQUIRED,
                            reason = "Close runner-up within $MIN_LEAD_MARGIN points — manual confirmation required",
                        )
                    } else {
                        item
                    }
                }
            }
        }
        return ranked
    }

    private fun validateEpisode(
        identity: ContentIdentity,
        candidate: ProviderCandidate,
        matched: MutableList<String>,
        mismatches: MutableList<String>,
    ): Boolean {
        if (identity.season != null && candidate.season != null && identity.season != candidate.season) {
            mismatches.add("Season mismatch (S${identity.season} vs S${candidate.season})")
            return false
        }
        if (identity.episode != null && candidate.episode != null && identity.episode != candidate.episode) {
            mismatches.add("Episode mismatch (E${identity.episode} vs E${candidate.episode})")
            return false
        }
        if (identity.season != null && candidate.season == identity.season &&
            identity.episode != null && candidate.episode == identity.episode
        ) {
            matched.add("Exact episode S${identity.season}E${identity.episode}")
        }
        return true
    }

    fun normalizeTitle(value: String): String = value
        .lowercase()
        .replace(Regex("""[^a-z0-9\s]"""), " ")
        .replace(Regex("""\b(the|a|an)\b"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()

    fun titleSimilarity(a: String, b: String): Double {
        val na = normalizeTitle(a)
        val nb = normalizeTitle(b)
        if (na.isEmpty() || nb.isEmpty()) return 0.0
        if (na == nb) return 1.0
        val tokensA = na.split(' ').toSet()
        val tokensB = nb.split(' ').toSet()
        val overlap = tokensA.intersect(tokensB).size.toDouble()
        val jaccard = overlap / tokensA.union(tokensB).size.toDouble()
        val levenshtein = 1.0 - (levenshteinDistance(na, nb).toDouble() / maxOf(na.length, nb.length))
        return maxOf(jaccard, levenshtein)
    }

    private fun levenshteinDistance(a: String, b: String): Int {
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(curr[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }
}
