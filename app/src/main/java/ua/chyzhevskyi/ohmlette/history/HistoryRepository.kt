package ua.chyzhevskyi.ohmlette.history

import org.json.JSONObject
import java.util.UUID

class HistoryRepository(private val dao: HistoryDao) {
    fun add(partNumber: String, isFile: Boolean, source: String, card: JSONObject): HistoryRecord {
        CardValidator.validate(card, partNumber)
        val record = HistoryRecord(
            UUID.randomUUID().toString(), System.currentTimeMillis(), partNumber.trim(),
            if(isFile) "file" else "url", CardValidator.sourceSummary(isFile, source),
            card.getJSONObject("classification").getString("label"), card.toString()
        )
        dao.insert(record)
        return record
    }
    fun list() = dao.list()
    fun get(id: String) = dao.get(id)
    fun delete(id: String) = dao.delete(id)
    fun setReviewed(id: String, reviewed: Boolean) = dao.setReviewed(id,if(reviewed) System.currentTimeMillis() else null)
    fun close() = dao.close()
}
