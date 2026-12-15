package ua.chyzhevskyi.ohmlette.history

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Blocking transport; call only from a worker. No UI or storage ownership. */
object FootprintClient {
    fun generate(endpoint:String,documentId:String,partNumber:String):String {
                val url=URL(endpoint+"/v1/footprints")
                require(url.protocol in listOf("http","https") && url.host.isNotBlank()) {"Перевірте адресу backend у Даташитах"}
                val connection=url.openConnection() as HttpURLConnection
                try {
                    connection.requestMethod="POST";connection.connectTimeout=10000;connection.readTimeout=240000;connection.doOutput=true
                    connection.setRequestProperty("Content-Type","application/json; charset=utf-8")
                    val request=JSONObject().put("documentId",documentId).put("partNumber",partNumber)
                    connection.outputStream.use {it.write(request.toString().toByteArray(Charsets.UTF_8))}
                    val code=connection.responseCode
                    val response=(if(code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use {it.readText()}?:error("Порожня відповідь")
                    val json=JSONObject(response)
                    require(code in 200..299) {json.optString("error","Помилка backend")}
                    require(json.has("pads") && json.has("status")) {"Некоректна відповідь геометрії"}
                    require(json.getJSONArray("pads").length()>0) {json.optString("reason","Не вдалося визначити корпус або розміри")}
                    return json.toString()
                } finally {connection.disconnect()}
    }
}
