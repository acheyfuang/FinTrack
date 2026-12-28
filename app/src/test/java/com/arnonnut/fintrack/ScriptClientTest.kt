package com.arnonnut.fintrack

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

class ScriptClientTest {
    private val requests = CopyOnWriteArrayList<String>()

    /** Local server that gives one response per request, in order. */
    private fun serve(vararg responses: (url: String) -> String): String {
        val server = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
        val url = "http://127.0.0.1:${server.localPort}/"
        thread(isDaemon = true) {
            server.use {
                responses.forEach { response ->
                    server.accept().use { socket ->
                        // one char per byte, to match Content-Length
                        val reader = socket.getInputStream().bufferedReader(Charsets.ISO_8859_1)
                        val head = generateSequence { reader.readLine() }
                            .takeWhile { it.isNotEmpty() }.toList()
                        val length = head.firstOrNull { it.startsWith("Content-Length:", true) }
                            ?.substringAfter(":")?.trim()?.toInt() ?: 0
                        val body = String(CharArray(length) { reader.read().toChar() })
                        requests += head.first() + "\n" +
                            String(body.toByteArray(Charsets.ISO_8859_1))
                        socket.getOutputStream().write(response(url).toByteArray())
                    }
                }
            }
        }
        return url
    }

    private val redirect = { url: String ->
        "HTTP/1.1 302 Found\r\nLocation: ${url}reply\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
    }

    private fun ok(body: String) = { _: String ->
        "HTTP/1.1 200 OK\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body"
    }

    private val serverError = { _: String ->
        "HTTP/1.1 500 Error\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
    }

    @Test
    fun postsThaiTextThenReadsReplyWithGet() {
        val url = serve(redirect, ok("logged"))
        assertEquals("logged", postToScript(url, "KEY\nK PLUS\nรายการเงินเข้า\n1.00 บาท"))
        assertEquals("POST / HTTP/1.1\nKEY\nK PLUS\nรายการเงินเข้า\n1.00 บาท", requests[0])
        assertTrue(requests[1].startsWith("GET /reply "))
    }

    @Test
    fun retriesOnlyWhenThePostItselfFailed() {
        assertThrows(IOException::class.java) { postToScript(serve(serverError), "x") }
        assertEquals("sent, but the reply was lost", postToScript(serve(redirect, serverError), "x"))
    }

    @Test
    fun reportsAWebPageAsAnError() {
        assertTrue(postToScript(serve(redirect, ok("<html>")), "x").startsWith("error"))
    }
}
