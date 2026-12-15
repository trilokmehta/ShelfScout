package com.shelfscout.data.remote

import com.shelfscout.data.remote.model.GutendexBook
import com.shelfscout.data.remote.model.GutendexPage
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** Project Gutenberg catalogue through the free Gutendex API. No key needed. */
interface GutendexApi {
    /** Browse or search. Null parameters are left out of the request. [sort]: popular, ascending, descending. */
    @GET("books/")
    suspend fun books(
        @Query("search") search: String? = null,
        @Query("topic") topic: String? = null,
        @Query("languages") languages: String? = null,
        @Query("sort") sort: String? = null,
        @Query("page") page: Int? = null
    ): GutendexPage

    @GET("books/{id}/")
    suspend fun book(@Path("id") id: Int): GutendexBook
}
