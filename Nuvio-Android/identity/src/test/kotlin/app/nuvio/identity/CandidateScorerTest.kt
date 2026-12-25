package app.nuvio.identity

import app.nuvio.core.model.ContentIdentity
import app.nuvio.core.model.ContentType
import app.nuvio.core.model.MatchDecision
import app.nuvio.core.model.ProviderCandidate
import org.junit.Assert.assertEquals
import org.junit.Test

class CandidateScorerTest {
    private val office2005 = ContentIdentity(
        type = ContentType.SERIES,
        canonicalTitle = "The Office",
        year = 2005,
        imdbId = "tt0386676",
        originAddonId = "cinemeta",
        originItemId = "tt0386676",
        season = 2,
        episode = 1,
    )

    @Test
    fun rejectsYearMismatchAndMovieTypeMismatch() {
        val uk2001 = ProviderCandidate("p1", "/uk", "The Office", year = 2001, contentType = ContentType.SERIES)
        val movie2016 = ProviderCandidate("p1", "/m", "Office", year = 2016, contentType = ContentType.MOVIE)

        assertEquals(MatchDecision.REJECT, CandidateScorer.scoreCandidate(office2005, uk2001).decision)
        assertEquals(MatchDecision.REJECT, CandidateScorer.scoreCandidate(office2005, movie2016).decision)
    }

    @Test
    fun autoAcceptsExactImdbAndType() {
        val exact = ProviderCandidate(
            providerId = "p1",
            providerItemUrl = "/office",
            title = "The Office",
            year = 2005,
            contentType = ContentType.SERIES,
            imdbId = "tt0386676",
            season = 2,
            episode = 1,
        )
        val res = CandidateScorer.scoreCandidate(office2005, exact)
        assertEquals(MatchDecision.AUTO_ACCEPT, res.decision)
        assertEquals(100, res.score)
    }

    @Test
    fun downgradesMissingYearToManualReview() {
        val noYear = ProviderCandidate("p1", "/office", "The Office", year = null, contentType = ContentType.SERIES)
        assertEquals(
            MatchDecision.MANUAL_CONFIRMATION_REQUIRED,
            CandidateScorer.scoreCandidate(office2005, noYear).decision,
        )
    }
}
