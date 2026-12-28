package com.arnonnut.fintrack

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Returns the script's reply. Throws IOException if the message should be sent again. */
fun postToScript(url: String, body: String): String {
    val post = open(url)
    val replyUrl: String
    try {
        // followed by hand below, to tell a failed POST from a failed GET
        post.instanceFollowRedirects = false
        post.doOutput = true // makes it a POST
        post.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
        post.outputStream.use { it.write(body.toByteArray()) }

        val code = post.responseCode
        if (code == 429 || code >= 500) throw IOException("HTTP $code")
        if (code !in 300..399) return "error: HTTP $code"
        replyUrl = post.getHeaderField("Location") ?: return "error: no redirect"
    } finally {
        post.disconnect()
    }

    // the script has already run, so don't retry from here
    return try {
        val reply = open(replyUrl).inputStream.bufferedReader().use { it.readText() }.trim()
        // HTML means a Google login or error page
        if (reply.startsWith("<")) "error: got a web page, check the URL and who has access" else reply
    } catch (_: IOException) {
        "sent, but the reply was lost"
    }
}

private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
    connectTimeout = 30_000
    readTimeout = 30_000
}
