package com.shelfscout.data.remote

import com.shelfscout.data.remote.model.OpenLibraryAuthorResponse
import com.shelfscout.data.remote.model.OpenLibraryAuthorWorksResponse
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
        @Query("fields") fields: String = "key,title,author_name,publisher,first_publish_year,cover_i,ebook_access",
        @Query("offset") offset: Int = 0,
        @Query("sort") sort: String? = null
    ): OpenLibrarySearchResponse

    /** What readers are opening right now. [period]: daily, weekly, monthly. */
    @GET("trending/{period}.json")
    suspend fun trending(
        @Path("period") period: String,
        @Query("limit") limit: Int = 20
    ): com.shelfscout.data.remote.model.OpenLibraryTrendingResponse

    /**
     * Open Library search limited to books with public ebook access, optionally by subject. Used as the
     * fallback when Gutendex is unavailable. Results carry [ia] identifiers for Internet Archive full text.
     */
    @GET("search.json")
    suspend fun searchPublicEbooks(
        @Query("q") query: String = "ebook_access:public",
        @Query("subject") subject: String? = null,
        @Query("limit") limit: Int = 30,
        @Query("fields") fields: String = "key,title,author_name,first_publish_year,ebook_access,has_fulltext,ia,language,cover_i"
    ): OpenLibrarySearchResponse

    @GET("works/{key}.json")
    suspend fun getWork(@Path("key") key: String): OpenLibraryWorkResponse

    @GET("editions/{workKey}.json")
    suspend fun getEditions(
        @Path("workKey") workKey: String,
        @Query("limit") limit: Int = 10
    ): OpenLibraryEditionsResponse

    /** Author profile (name, bio, photo ids). [key] is the bare author key, for example OL23919A. */
    @GET("authors/{key}.json")
    suspend fun getAuthor(@Path("key") key: String): OpenLibraryAuthorResponse

    /** Works by an author, in Open Library's order. */
    @GET("authors/{key}/works.json")
    suspend fun getAuthorWorks(
        @Path("key") key: String,
        @Query("limit") limit: Int = 30
    ): OpenLibraryAuthorWorksResponse
}
