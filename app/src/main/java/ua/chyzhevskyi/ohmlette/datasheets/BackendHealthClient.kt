package ua.chyzhevskyi.ohmlette.datasheets

import java.net.HttpURLConnection
import java.net.URI

/** A small HTTP probe independent of Android UI. */
class BackendHealthClient {
    fun check(endpoint: String): String {
        val uri = try { URI(endpoint.trim()) } catch (_: Exception) { error("Перевірте адресу backend") }
        require(uri.scheme in listOf("http", "https") && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.query == null && uri.fragment == null) { "Вкажіть HTTP(S)-адресу backend без параметрів" }
        val connection = URI(uri.toString().trimEnd('/') + "/health").toURL().openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.instanceFollowRedirects = false
            val code = connection.responseCode
            require(code == 200) { "Backend повернув HTTP $code" }
            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(4097)
                var size = 0
                while(size < buffer.size) {
                    val read = reader.read(buffer, size, buffer.size-size)
                    if(read < 0) break
                    size += read
                }
                require(size <= 4096) { "Завелика відповідь backend" }
                String(buffer, 0, size)
            }
            return text
        } finally { connection.disconnect() }
    }
}
