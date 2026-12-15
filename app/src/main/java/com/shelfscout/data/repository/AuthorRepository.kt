package com.shelfscout.data.repository

import com.shelfscout.domain.model.BookDomain
import com.shelfscout.domain.trending.WorkSignal

/** An author's page: bio (if Open Library has one) and their works. */
data class AuthorProfile(val bio: String?, val books: List<BookDomain>)

interface AuthorRepository {
    /** Works in the trending list for [period] ("daily", "weekly", "monthly"), in list order, with their authors. */
    suspend fun trendingWorks(period: String, limit: Int = 30): Result<List<WorkSignal>>
    /** Well-rated works (optionally in [subjects]) with at least [minRatingCount] ratings, best rated first. */
    suspend fun ratedWorks(subjects: List<String>, minRatingCount: Int, limit: Int = 100): Result<List<WorkSignal>>
    /** Bio and popular works for one author key (for example OL23919A). */
    suspend fun authorProfile(authorKey: String): Result<AuthorProfile>
}
