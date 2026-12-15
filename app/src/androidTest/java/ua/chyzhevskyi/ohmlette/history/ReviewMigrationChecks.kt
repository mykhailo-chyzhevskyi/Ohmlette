package ua.chyzhevskyi.ohmlette.history

import android.content.Context
import android.content.ContentValues

class ReviewMigrationChecks(private val context: Context) {
    fun run(): String {
        val name="review-migration-${java.util.UUID.randomUUID()}.db"
        var dao: HistoryDao?=null
        var passed=0
        fun verify(block: () -> Unit) {block();passed++}
        val original="""{"status":"unverified","summary":"original evidence"}"""
        try {
            // Actual old on-disk schema, not the version-2 onCreate path.
            context.openOrCreateDatabase(name,Context.MODE_PRIVATE,null).use { db ->
                db.execSQL("""CREATE TABLE history(sequence INTEGER PRIMARY KEY AUTOINCREMENT,id TEXT UNIQUE NOT NULL,
                    created_at INTEGER NOT NULL,part_number TEXT NOT NULL,source_kind TEXT NOT NULL,source_summary TEXT NOT NULL,
                    result_summary TEXT NOT NULL,result_json TEXT NOT NULL,status TEXT NOT NULL CHECK(status='ready'))""")
                db.insertOrThrow("history",null,ContentValues().apply {
                    put("id","old");put("created_at",123L);put("part_number","PART1");put("source_kind","url")
                    put("source_summary","https://example.org/test.pdf");put("result_summary","Діод");put("result_json",original);put("status","ready")
                })
                db.version=1
            }
            dao=HistoryDao(context,name)
            verify {val record=dao!!.get("old")!!;check(record.reviewedAt == null && record.resultJson == original && record.createdAt == 123L)}
            dao!!.setReviewed("old",999L);dao!!.close();dao=HistoryDao(context,name)
            verify {check(dao!!.get("old")!!.reviewedAt == 999L)}
            verify {check(dao!!.get("old")!!.resultJson == original && dao!!.get("old")!!.status == "ready")}
            dao!!.setReviewed("old",null);dao!!.close();dao=HistoryDao(context,name)
            verify {check(dao!!.get("old")!!.reviewedAt == null && dao!!.list().size == 1)}
            dao!!.insert(dao!!.get("old")!!.copy(id="repeat",createdAt=124L))
            dao!!.setReviewed("old",1000L)
            verify {check(dao!!.get("repeat")!!.reviewedAt == null && dao!!.list().first().id == "repeat")}
            verify {check(runCatching {dao!!.setReviewed("missing",999L)}.isFailure)}
            return "PASS $passed review checks: v1 migration preserves data, review/unreview survives reopen, AI JSON unchanged, repeats independent, missing record rejected"
        } finally {dao?.close();context.deleteDatabase(name)}
    }
}

