package com.shelfscout.domain.trending

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthorRankerTest {
    private val rowling = AuthorRef("OL1A", "J. K. Rowling")
    private val tolkien = AuthorRef("OL2A", "J. R. R. Tolkien")
    private val gaiman = AuthorRef("OL3A", "Neil Gaiman")

    private fun work(id: String, vararg authors: AuthorRef, avg: Double? = null, votes: Int? = null) =
        WorkSignal(id, "Title $id", authors.toList(), avg, votes)

    @Test fun emptyInputGivesNoAuthors() {
        assertEquals(emptyList<AuthorRank>(), AuthorRanker.trending(emptyList()))
        assertEquals(emptyList<AuthorRank>(), AuthorRanker.bestRated(emptyList()))
    }

    @Test fun trendingRanksByNumberOfListedBooks() {
        val works = listOf(
            work("w1", tolkien),
            work("w2", rowling),
            work("w3", rowling),
            work("w4", gaiman),
            work("w5", rowling)
        )
        val ranked = AuthorRanker.trending(works)
        assertEquals(listOf("OL1A", "OL2A", "OL3A"), ranked.map { it.key })
        assertEquals(3, ranked.first().bookCount)
        assertEquals(listOf("w2", "w3", "w5"), ranked.first().workIds)
        assertEquals(null, ranked.first().score)
    }

    @Test fun trendingTiesGoToTheAuthorWhoAppearsEarlierInTheList() {
        val works = listOf(work("w1", gaiman), work("w2", rowling), work("w3", tolkien), work("w4", rowling), work("w5", gaiman))
        // Gaiman and Rowling both have 2 books; Gaiman's first book is earlier in the list
        assertEquals(listOf("OL3A", "OL1A", "OL2A"), AuthorRanker.trending(works).map { it.key })
    }

    @Test fun trendingCountsAnAuthorOncePerBookEvenIfCreditedTwice() {
        val works = listOf(work("w1", rowling, rowling), work("w2", tolkien))
        val rowlingRank = AuthorRanker.trending(works).first { it.key == "OL1A" }
        assertEquals(1, rowlingRank.bookCount)
    }

    @Test fun trendingRespectsLimit() {
        val works = listOf(work("w1", rowling), work("w2", tolkien), work("w3", gaiman))
        assertEquals(2, AuthorRanker.trending(works, limit = 2).size)
    }

    @Test fun bestRatedIgnoresBooksWithTooFewRatings() {
        val works = listOf(
            work("few", gaiman, avg = 5.0, votes = 3),
            work("enough", rowling, avg = 4.0, votes = 60)
        )
        val ranked = AuthorRanker.bestRated(works)
        assertEquals(listOf("OL1A"), ranked.map { it.key })
    }

    @Test fun bestRatedIgnoresWorksWithoutRatings() {
        val works = listOf(work("none", gaiman), work("ok", rowling, avg = 4.0, votes = 120))
        assertEquals(listOf("OL1A"), AuthorRanker.bestRated(works).map { it.key })
    }

    @Test fun bestRatedMinimumIsInclusive() {
        val works = listOf(work("edge", rowling, avg = 4.0, votes = AuthorRanker.MIN_RATING_COUNT))
        assertEquals(1, AuthorRanker.bestRated(works).size)
    }

    @Test fun weightedRatingMatchesFormula() {
        // v = m: half the weight on the book's own average, half on the prior
        assertEquals(4.0, AuthorRanker.weightedRating(5.0, 50, 50.0, 3.0), 1e-9)
        // many votes: the book's own average dominates
        assertTrue(AuthorRanker.weightedRating(5.0, 5000, 50.0, 3.0) > 4.9)
        // only just enough votes: pulled noticeably towards the prior
        assertTrue(AuthorRanker.weightedRating(5.0, 50, 50.0, 3.0) < 5.0)
    }

    @Test fun bestRatedRewardsSeveralGoodBooksOverOneLuckyBook() {
        // Same rating and votes everywhere, so the order comes only from the number of good books.
        val works = listOf(
            work("a1", rowling, avg = 4.5, votes = 100),
            work("b1", tolkien, avg = 4.5, votes = 100),
            work("b2", tolkien, avg = 4.5, votes = 100),
            work("b3", tolkien, avg = 4.5, votes = 100),
            work("x", gaiman, avg = 2.0, votes = 100)
        )
        val ranked = AuthorRanker.bestRated(works)
        assertEquals(listOf("OL2A", "OL1A", "OL3A"), ranked.map { it.key })
        val tolkienRank = ranked.first()
        assertEquals(3, tolkienRank.bookCount)
        assertEquals(300, tolkienRank.ratingVotes)
        // expected values: WR(4.5) = 2/3 * 4.5 + 1/3 * 4.0 = 4.333..., prior C = 4.0
        val expected = (3 * (2.0 / 3 * 4.5 + 1.0 / 3 * 4.0) + 3 * 4.0) / 6
        assertEquals(expected, tolkienRank.score!!, 1e-9)
    }

    @Test fun bestRatedScoreStaysOnFivePointScale() {
        val works = listOf(work("w", rowling, avg = 5.0, votes = 10_000))
        val score = AuthorRanker.bestRated(works).single().score!!
        assertTrue(score in 0.0..5.0)
    }

    @Test fun bestRatedTiesGoToMoreVotesThenEarlierPosition() {
        // identical ratings and vote counts: first listed author wins the tie
        val works = listOf(
            work("g", gaiman, avg = 4.0, votes = 80),
            work("r", rowling, avg = 4.0, votes = 80)
        )
        assertEquals(listOf("OL3A", "OL1A"), AuthorRanker.bestRated(works).map { it.key })
    }

    @Test fun bestRatedRespectsLimit() {
        val works = listOf(
            work("r", rowling, avg = 4.0, votes = 80),
            work("t", tolkien, avg = 3.0, votes = 80),
            work("g", gaiman, avg = 2.0, votes = 80)
        )
        assertEquals(2, AuthorRanker.bestRated(works, limit = 2).size)
    }
}
