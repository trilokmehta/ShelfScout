package com.shelfscout.data.remote

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.io.OutputStream

/** The book is larger than the in-app reader accepts. */
class TextTooLargeException : IOException("This book is too large to read in the app")

/**
 * Streams a plain text book to [out]. HTTPS only, redirects must stay on HTTPS, and the download stops
 * as soon as it passes [maxBytes]. Blocking: call it from Dispatchers.IO.
 */
class TextDownloader(private val client: OkHttpClient) {

    fun download(url: String, out: OutputStream, maxBytes: Long = MaxBytes) {
        if (!url.startsWith("https://")) throw IOException("Only secure (HTTPS) links are opened")
        val request = Request.Builder().url(url).header("Accept", "text/plain, */*").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Server returned ${response.code}")
            if (!response.request.url.isHttps) throw IOException("Redirected to an unencrypted address")
            val contentType = response.header("Content-Type").orEmpty()
            if (contentType.startsWith("text/html", ignoreCase = true)) {
                throw IOException("The server returned a web page instead of book text")
            }
            val body = response.body ?: throw IOException("Empty response")
            if (body.contentLength() > maxBytes) throw TextTooLargeException()
            body.source().use { source ->
                val buffer = okio.Buffer()
                var total = 0L
                while (true) {
                    val read = source.read(buffer, ChunkBytes)
                    if (read == -1L) break
                    total += read
                    if (total > maxBytes) throw TextTooLargeException()
                    buffer.writeTo(out)
                }
            }
        }
    }

    companion object {
        /** Gutenberg novels are well under this; the cap protects memory and data use. */
        const val MaxBytes: Long = 12L * 1024 * 1024
        private const val ChunkBytes = 8192L
    }
}
