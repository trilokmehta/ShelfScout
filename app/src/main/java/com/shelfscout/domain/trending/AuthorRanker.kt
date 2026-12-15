package com.shelfscout.domain.trending

/** One author credited on a work. [key] is the Open Library author key (for example OL23919A). */
data class AuthorRef(val key: String, val name: String)

/** A work as the ranking needs it: its position in the source list plus its rating signals, when known. */
data class WorkSignal(
    val workId: String,
    val title: String,
    val authors: List<AuthorRef>,
    val ratingAverage: Double? = null,
    val ratingCount: Int? = null
)

/**
 * One ranked author. For trending lists [bookCount] is the number of listed books and [score] is null.
 * For best-rated lists [bookCount] is the number of qualifying rated books, [ratingVotes] the sum of their
 * rating counts and [score] the author score on the 0 to 5 scale described in [AuthorRanker.bestRated].
 */
data class AuthorRank(
    val key: String,
    val name: String,
    val bookCount: Int,
    val ratingVotes: Int,
    val score: Double?,
    val workIds: List<String>
)

/**
 * Pure ranking for the Trending tab's Authors view. No Android or network code, so it is unit tested on the JVM.
 */
object AuthorRanker {
    /**
     * Minimum number of reader ratings a book needs to count towards "best rated" (about 50, as in the issue).
     * Books below it are ignored, so a single 3-vote book cannot put an author on the list.
     */
    const val MIN_RATING_COUNT = 50

    /**
     * Prior strength for authors, in books. An author's score is averaged with [PRIOR_BOOKS] extra books that
     * have the global mean rating, so one great book ranks below an author with several great books.
     */
    const val PRIOR_BOOKS = 3.0

    private class Tally(val ref: AuthorRef, val firstPosition: Int) {
        var bookCount = 0
        var ratingVotes = 0
        var weightSum = 0.0
        val workIds = mutableListOf<String>()
    }

    /**
     * Trending authors: authors ranked by how many of the listed books they wrote.
     * Ties go to the author whose first listed book comes earlier (the list is already in trending order).
     * [works] must be in list order; each author is counted once per book even if credited twice.
     */
    fun trending(works: List<WorkSignal>, limit: Int = 30): List<AuthorRank> {
        val tallies = LinkedHashMap<String, Tally>()
        works.forEachIndexed { position, work ->
            work.authors.distinctBy { it.key }.forEach { author ->
                val tally = tallies.getOrPut(author.key) { Tally(author, position) }
                tally.bookCount++
                tally.workIds += work.workId
            }
        }
        return tallies.values
            .sortedWith(compareByDescending<Tally> { it.bookCount }.thenBy { it.firstPosition })
            .take(limit)
            .map { it.toRank(score = null) }
    }

    /**
     * Best-rated authors. Only works with at least [minRatingCount] ratings and a known average count.
     *
     * Formula (documented here as the single source of truth):
     * 1. C = mean of the average rating over all qualifying works (the "prior" rating).
     * 2. For each qualifying work with average R and vote count v, the weighted rating is
     *    WR = v / (v + m) * R + m / (v + m) * C, where m = [minRatingCount].
     *    This is the IMDb-style Bayesian average: few votes pull the rating towards C.
     * 3. For each author with n qualifying works and WR values w_i:
     *    score = (sum of w_i + PRIOR_BOOKS * C) / (n + PRIOR_BOOKS).
     *    Authors with several well-rated books beat a single lucky book; the score stays on the 0 to 5 scale.
     * Authors are sorted by score, then by total ratings, then by their first listed position.
     */
    fun bestRated(works: List<WorkSignal>, minRatingCount: Int = MIN_RATING_COUNT, limit: Int = 30): List<AuthorRank> {
        val qualifying = works.withIndex().mapNotNull { (position, work) ->
            val average = work.ratingAverage
            val votes = work.ratingCount
            if (average != null && votes != null && votes >= minRatingCount && work.authors.isNotEmpty()) {
                Triple(position, work, average) to votes
            } else null
        }
        if (qualifying.isEmpty()) return emptyList()

        val priorRating = qualifying.map { it.first.third }.average()
        val minVotes = minRatingCount.toDouble()
        val tallies = LinkedHashMap<String, Tally>()
        for ((triple, votes) in qualifying) {
            val (position, work, average) = triple
            val weighted = weightedRating(average, votes, minVotes, priorRating)
            work.authors.distinctBy { it.key }.forEach { author ->
                val tally = tallies.getOrPut(author.key) { Tally(author, position) }
                tally.bookCount++
                tally.ratingVotes += votes
                tally.weightSum += weighted
                tally.workIds += work.workId
            }
        }
        return tallies.values
            .map { tally ->
                val score = (tally.weightSum + PRIOR_BOOKS * priorRating) / (tally.bookCount + PRIOR_BOOKS)
                tally.toRank(score)
            }
            .sortedWith(
                compareByDescending<AuthorRank> { it.score ?: 0.0 }
                    .thenByDescending { it.ratingVotes }
                    .thenBy { tallies.getValue(it.key).firstPosition }
            )
            .take(limit)
    }

    /** Bayesian weighted rating for one work: pulls [average] towards [priorRating] when [votes] is small. */
    fun weightedRating(average: Double, votes: Int, minVotes: Double, priorRating: Double): Double {
        val v = votes.toDouble()
        return (v / (v + minVotes)) * average + (minVotes / (v + minVotes)) * priorRating
    }

    private fun Tally.toRank(score: Double?) = AuthorRank(
        key = ref.key,
        name = ref.name,
        bookCount = bookCount,
        ratingVotes = ratingVotes,
        score = score,
        workIds = workIds.toList()
    )
}
