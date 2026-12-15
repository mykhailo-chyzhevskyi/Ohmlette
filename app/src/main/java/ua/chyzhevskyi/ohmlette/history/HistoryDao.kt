package ua.chyzhevskyi.ohmlette.history

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class HistoryRecord(
    val id: String, val createdAt: Long, val partNumber: String,
    val sourceKind: String, val sourceSummary: String,
    val resultSummary: String, val resultJson: String, val status: String = "ready",
    val reviewedAt: Long? = null
)

class HistoryDao(context: Context, databaseName: String = "ohmlette-history.db") : SQLiteOpenHelper(context.applicationContext, databaseName, null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE history (
            sequence INTEGER PRIMARY KEY AUTOINCREMENT,
            id TEXT UNIQUE NOT NULL,
            created_at INTEGER NOT NULL,
            part_number TEXT NOT NULL,
            source_kind TEXT NOT NULL,
            source_summary TEXT NOT NULL,
            result_summary TEXT NOT NULL,
            result_json TEXT NOT NULL,
            reviewed_at INTEGER,
            status TEXT NOT NULL CHECK(status = 'ready'))""")
        db.execSQL("CREATE INDEX history_time ON history(created_at DESC, sequence DESC)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if(oldVersion == 1 && newVersion == 2) db.execSQL("ALTER TABLE history ADD COLUMN reviewed_at INTEGER")
        else error("Потрібна явна міграція історії $oldVersion → $newVersion")
    }
    fun insert(record: HistoryRecord) {
        val values = ContentValues().apply {
            put("id", record.id); put("created_at", record.createdAt)
            put("part_number", record.partNumber); put("source_kind", record.sourceKind)
            put("source_summary", record.sourceSummary); put("result_summary", record.resultSummary)
            put("result_json", record.resultJson); put("status", record.status)
            if(record.reviewedAt == null) putNull("reviewed_at") else put("reviewed_at",record.reviewedAt)
        }
        writableDatabase.insertOrThrow("history", null, values)
    }
    fun list(): List<HistoryRecord> = read(null, null)
    fun get(id: String): HistoryRecord? = read("id = ?", arrayOf(id)).firstOrNull()
    private fun read(selection: String?, args: Array<String>?): List<HistoryRecord> {
        return readableDatabase.query("history", null, selection, args, null, null, "created_at DESC, sequence DESC").use { cursor ->
            buildList {
                fun text(name: String) = cursor.getString(cursor.getColumnIndexOrThrow(name))
                while(cursor.moveToNext()) add(HistoryRecord(
                    text("id"), cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
                    text("part_number"), text("source_kind"), text("source_summary"),
                    text("result_summary"), text("result_json"), text("status"),
                    cursor.getColumnIndexOrThrow("reviewed_at").let { if(cursor.isNull(it)) null else cursor.getLong(it) }
                ))
            }
        }
    }
    fun delete(id: String) { writableDatabase.delete("history", "id = ?", arrayOf(id)) }
    fun setReviewed(id: String, time: Long?) {
        val values=ContentValues().apply { if(time == null) putNull("reviewed_at") else put("reviewed_at",time) }
        check(writableDatabase.update("history",values,"id = ?",arrayOf(id)) == 1) { "Картку більше не знайдено" }
    }
}
