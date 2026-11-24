package ua.chyzhevskyi.ohmlette

import com.sun.net.httpserver.HttpServer
import org.junit.Assert.*
import org.junit.Test
import ua.chyzhevskyi.ohmlette.datasheets.BackendHealthClient
import java.net.InetSocketAddress

class BackendHealthClientTest {
    private fun response(code: Int, body: String, test: (String) -> Unit) {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/health") { exchange ->
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(code, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try { test("http://127.0.0.1:${server.address.port}") } finally { server.stop(0) }
    }
    @Test fun readsHealth() = response(200, "{\"status\":\"ok\"}") { url ->
        assertEquals("{\"status\":\"ok\"}", BackendHealthClient().check("  $url/  "))
    }
    @Test fun rejectsHttpError() = response(503, "down") { url ->
        assertTrue(runCatching { BackendHealthClient().check(url) }.exceptionOrNull()!!.message!!.contains("503"))
    }
    @Test fun rejectsOversizedBody() = response(200, "a".repeat(5000)) { url ->
        assertTrue(runCatching { BackendHealthClient().check(url) }.isFailure)
    }
    @Test fun rejectsInvalidAddress() {
        for(url in listOf("", "file:///tmp/a", "http://", "http://user:password@localhost"))
            assertTrue(runCatching { BackendHealthClient().check(url) }.isFailure)
    }
    @Test fun reportsUnavailableServer() {
        val socket = java.net.ServerSocket(0)
        val port = socket.localPort
        socket.close()
        assertTrue(runCatching { BackendHealthClient().check("http://127.0.0.1:$port") }.isFailure)
    }
}
