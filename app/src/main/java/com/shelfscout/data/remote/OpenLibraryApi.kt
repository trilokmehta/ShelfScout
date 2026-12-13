package com.shelfscout.data.remote

import com.shelfscout.data.remote.model.OpenLibraryEditionsResponse
import com.shelfscout.data.remote.model.OpenLibrarySearchResponse
import com.shelfscout.data.remote.model.OpenLibraryWorkResponse
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface OpenLibraryApi {
    /** Free-text search: matches title, author, ISBN and publisher, case-insensitively. */
    @GET("search.json")
    suspend fun search(
        @Query("q") query: String,
        @Query("limit") limit: Int = 25,
        @Query("fields") fields: String = "key,title,author_name,publisher,first_publish_year,cover_i"
    ): OpenLibrarySearchResponse

    @GET("works/{key}.json")
    suspend fun getWork(@Path("key") key: String): OpenLibraryWorkResponse

    @GET("editions/{workKey}.json")
    suspend fun getEditions(
        @Path("workKey") workKey: String,
        @Query("limit") limit: Int = 10
    ): OpenLibraryEditionsResponse
}
