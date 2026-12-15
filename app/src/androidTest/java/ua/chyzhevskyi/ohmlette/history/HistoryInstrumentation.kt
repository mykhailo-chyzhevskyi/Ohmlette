package ua.chyzhevskyi.ohmlette.history

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import org.json.JSONArray
import org.json.JSONObject

/** Real-device SQLite and protocol tests, using only the Android test framework. */
class HistoryInstrumentation : Instrumentation() {
    private var mode = "database"
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); mode = arguments?.getString("mode") ?: "database"; start() }
    override fun onStart() {
        if(mode == "selection-data") {
            try {
                val original=JSONObject("""{"parameters":[{"name":"VDS","page":1},{"name":"RDS","page":2}],"attributes":[{"name":"Канал","value":"N-channel"}],"identity":[{"name":"package","value":"SOT-23"}]}""")
                val selected=ua.chyzhevskyi.ohmlette.datasheets.selectedAnalysisCard(original,setOf(1,99),setOf(0))
                check(original.getJSONArray("parameters").length()==2)
                check(selected.getJSONArray("parameters").getJSONObject(0).getString("name")=="RDS")
                check(selected.getJSONObject("originalAnalysis").getJSONArray("parameters").length()==2)
                check(selected.getJSONObject("localSelection").getInt("selectedCount")==2)
                check(selected.getJSONObject("localSelection").getInt("totalAvailable")==3)
                check(selected.getJSONArray("identity").getJSONObject(0).getString("value")=="SOT-23")
                finish(Activity.RESULT_OK,Bundle().apply {putString("stream","PASS selection subset, sources, original analysis, metadata and immutability")})
            } catch(error:Throwable) {finish(Activity.RESULT_CANCELED,Bundle().apply {putString("stream","FAIL ${error.stackTraceToString()}")})}
            return
        }
        if(mode == "review-data") {
            try {finish(Activity.RESULT_OK,Bundle().apply {putString("stream","\n${ReviewMigrationChecks(targetContext).run()}\n")})}
            catch(error: Throwable) {finish(Activity.RESULT_CANCELED,Bundle().apply {putString("stream","\nFAIL ${error.stackTraceToString()}")})}
            return
        }
        if(mode == "health-data") {
            try { finish(Activity.RESULT_OK,Bundle().apply {putString("stream","\n${HealthAndroidChecks(this@HistoryInstrumentation).run()}\n")}) }
            catch(error: Throwable) {finish(Activity.RESULT_CANCELED,Bundle().apply {putString("stream","\nFAIL ${error.stackTraceToString()}")})}
            return
        }
        if(mode.startsWith("ui")) {
            try {
                val result = HistoryUiHarness(this).run(mode)
                finish(Activity.RESULT_OK, Bundle().apply { putString("stream", "\n$result\n") })
            } catch(error: Throwable) {
                finish(Activity.RESULT_CANCELED, Bundle().apply { putString("stream", "\nFAIL ${error.stackTraceToString()}"); putString("failure", error.toString()) })
            }
            return
        }
        val name = "history-test-${java.util.UUID.randomUUID()}.db"
        var repository: HistoryRepository? = null
        val log = StringBuilder()
        var passed = 0
        fun test(label: String, block: () -> Unit) { block(); passed++; log.appendLine("PASS $label") }
        fun fixture(part: String) = JSONObject().apply {
            put("schemaVersion", 1); put("partNumber", part); put("status", "unverified")
            put("documentId", "a".repeat(64)); put("pageCount", 3); put("summary", "Test card")
            put("classification", JSONObject().put("type", "diode").put("label", "Діод").put("method", "test").put("unverified", true))
            put("partFound", true)
            put("evidence", JSONArray().put(JSONObject().put("page", 3).put("quote", "Test evidence $part").put("status", "unverified")))
            put("parameters", JSONArray()); put("limitations", JSONArray().put("Unverified"))
        }
        try {
            repository = HistoryRepository(HistoryDao(targetContext, name))
            var repo = repository!!
            test("empty") { check(repo.list().isEmpty()) }
            val first = repo.add("PART1", false, "https://example.org/data.pdf?token=secret#page=3", fixture("PART1"))
            val second = repo.add("PART2", true, "content://private/file", fixture("PART2"))
            test("two inputs and own results") {
                check(repo.get(first.id)!!.partNumber == "PART1")
                check(JSONObject(repo.get(second.id)!!.resultJson).getString("partNumber") == "PART2")
                check(repo.list().first().id == second.id)
            }
            val repeated = repo.add("PART1", false, "https://example.org/data.pdf", fixture("PART1"))
            test("repeat appends") { check(repeated.id != first.id && repo.list().size == 3) }
            test("redacted source") {
                check(repo.get(first.id)!!.sourceSummary == "https://example.org/data.pdf")
                check(repo.get(second.id)!!.sourceSummary == "PDF-файл")
            }
            repo.close()
            repo = HistoryRepository(HistoryDao(targetContext, name)); repository = repo
            test("close and reopen") { check(repo.list().size == 3 && repo.get(first.id) != null) }
            test("incomplete result not inserted") {
                val before = repo.list().size
                check(runCatching { repo.add("PART1", false, "", JSONObject().put("error", "bad")) }.isFailure)
                check(repo.list().size == before)
            }
            test("wrong input not inserted") {
                check(runCatching { repo.add("WRONG", true, "", fixture("PART1")) }.isFailure)
                check(repo.list().size == 3)
            }
            test("bad evidence not inserted") {
                val bad = fixture("PART1")
                bad.getJSONArray("evidence").getJSONObject(0).put("page", 99)
                check(runCatching { repo.add("PART1", true, "", bad) }.isFailure)
                check(repo.list().size == 3)
            }
            repo.delete(first.id)
            repo.close()
            repo = HistoryRepository(HistoryDao(targetContext, name)); repository = repo
            test("delete survives reopen") { check(repo.get(first.id) == null && repo.list().size == 2) }
            val unknown = fixture("NO-PART").put("partFound", false).put("evidence", JSONArray())
            unknown.getJSONObject("classification").put("type", "unknown").put("label", "Не визначено")
            test("completed unknown result accepted") { repo.add("NO-PART", true, "", unknown); check(repo.list().size == 3) }
            finish(Activity.RESULT_OK, Bundle().apply { putString("stream", "\n$log\n$passed tests passed\n"); putInt("passed", passed) })
        } catch(error: Throwable) {
            finish(Activity.RESULT_CANCELED, Bundle().apply { putString("stream", "\n$log\nFAIL ${error.stackTraceToString()}"); putString("failure", error.toString()) })
        } finally {
            repository?.close()
            targetContext.deleteDatabase(name)
        }
    }
}
