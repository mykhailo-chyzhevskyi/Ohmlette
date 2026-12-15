package ua.chyzhevskyi.ohmlette.history

import org.json.JSONObject
import java.net.URI

object CardValidator {
    fun validate(card: JSONObject, expectedPart: String) {
        require(card.getInt("schemaVersion") == 1) { "Непідтримувана версія картки" }
        require(card.getString("partNumber").equals(expectedPart.trim(), true)) { "Артикул відповіді не збігається із запитом" }
        require(card.getString("status") == "unverified") { "Некоректний статус картки" }
        require(card.getString("documentId").matches(Regex("[a-f0-9]{64}"))) { "Некоректний документ" }
        val pages = card.getInt("pageCount")
        require(pages in 1..100 && card.getString("summary").isNotBlank()) { "Неповна картка" }
        val classification = card.getJSONObject("classification")
        require(classification.getString("type") in setOf("diode", "resistor", "capacitor", "inductor", "mosfet", "ic", "unknown"))
        require(classification.getString("label").isNotBlank() && classification.getString("method").isNotBlank())
        require(classification.get("unverified") is Boolean && classification.getBoolean("unverified"))
        val evidence = card.getJSONArray("evidence")
        require(evidence.length() <= 12)
        require(card.get("partFound") is Boolean)
        require(card.getBoolean("partFound") == (evidence.length() > 0))
        for (i in 0 until evidence.length()) {
            val item = evidence.getJSONObject(i)
            require(item.getInt("page") in 1..pages && item.getString("quote").isNotBlank())
            require(item.getString("status") == "unverified")
        }
        val parameters=card.getJSONArray("parameters")
        require(parameters.length()<=40) {"Забагато параметрів"}
        for(i in 0 until parameters.length()) {
            val item=parameters.getJSONObject(i)
            for(key in listOf("name","min","typ","max","unit","conditions","quote"))
                require(item.get(key) is String && item.getString(key).length<=2400) {"Некоректне поле параметра"}
            require(item.getString("name").isNotBlank() && item.getString("quote").isNotBlank())
            require(item.getString("kind") in setOf("operating","absolute_maximum","other"))
            require(item.getString("status")=="unverified" && item.getInt("page") in 1..pages)
        }
        val attributes=card.optJSONArray("attributes")
        if(attributes!=null) {
            require(attributes.length()<=20) {"Забагато властивостей"}
            for(i in 0 until attributes.length()) {
                val item=attributes.getJSONObject(i)
                for(key in listOf("name","value","conditions","quote")) require(item.get(key) is String && item.getString(key).length<=2400)
                require(item.getString("name").isNotBlank() && item.getString("value").isNotBlank() && item.getString("quote").isNotBlank())
                require(item.getInt("page") in 1..pages && item.getString("status")=="unverified")
            }
        }
        val limitations = card.getJSONArray("limitations")
        for (i in 0 until limitations.length()) require(limitations.get(i) is String)
    }

    fun sourceSummary(isFile: Boolean, source: String): String {
        if (isFile) return "PDF-файл"
        return runCatching {
            val uri = URI(source.trim())
            require(uri.scheme == "https" && !uri.host.isNullOrBlank())
            URI(uri.scheme, null, uri.host, uri.port, uri.path, null, null).toString()
        }.getOrDefault("PDF за посиланням")
    }
}
