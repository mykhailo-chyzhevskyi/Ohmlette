# Ohmlette — фактичний Android-код

Згенеровано локально. Без local.properties, кешів, PDF та секретів. Це знімок коду, не план.

### app/build.gradle.kts

```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
// Optional ASCII build path for Windows JVM test workers in a Cyrillic checkout.
providers.environmentVariable("OHMLETTE_BUILD_DIR").orNull?.let { layout.buildDirectory.set(file(it)) }
android {
    namespace = "ua.chyzhevskyi.ohmlette"
    compileSdk = 37
    defaultConfig {
        applicationId = "ua.chyzhevskyi.ohmlette"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "ua.chyzhevskyi.ohmlette.history.HistoryInstrumentation"
    }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.activity:activity-compose:1.12.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
```

### app/src/androidTest/java/ua/chyzhevskyi/ohmlette/history/HealthAndroidChecks.kt

```kotlin
package ua.chyzhevskyi.ohmlette.history

import android.app.Instrumentation
import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import ua.chyzhevskyi.ohmlette.datasheets.health.HealthComposition
import ua.chyzhevskyi.ohmlette.datasheets.health.domain.*
import ua.chyzhevskyi.ohmlette.datasheets.health.data.*
import ua.chyzhevskyi.ohmlette.datasheets.health.presentation.*

class HealthAndroidChecks(private val test: Instrumentation) {
    fun run(): String {
        var passed=0
        fun checkCase(block: () -> Unit) {block();passed++}
        checkCase { check(RealHealthRepository(fetch={"""{"status":"ok","ai":"test"}"""}).check("unused") == HealthResult.Success(ServerHealth("test"))) }
        checkCase { check(RealHealthRepository(fetch={"broken"}).check("unused") == HealthResult.Failure(HealthFailure.InvalidResponse)) }
        checkCase { check(RealHealthRepository(fetch={"""{"status":"down"}"""}).check("unused") == HealthResult.Failure(HealthFailure.InvalidResponse)) }
        checkCase { check(RealHealthRepository(fetch={"""{"status":"ok","ai":123}"""}).check("unused") == HealthResult.Failure(HealthFailure.InvalidResponse)) }
        for(result in listOf(HealthResult.Success(ServerHealth("fake")),HealthResult.Failure(HealthFailure.Network))) checkCase {
            val fake=FakeHealthRepository(result); val store=ViewModelStore()
            lateinit var vm: HealthViewModel
            try {
                test.runOnMainSync {
                    vm=ViewModelProvider(store,HealthComposition.factory(fake))[HealthViewModel::class.java]
                    vm.check("http://not-a-real-host.invalid")
                    check(vm.state is HealthUiState.Loading)
                }
                var state: HealthUiState=HealthUiState.Idle
                val end=SystemClock.uptimeMillis()+15000
                do { SystemClock.sleep(100);test.runOnMainSync {state=vm.state} } while(state is HealthUiState.Loading && SystemClock.uptimeMillis()<end)
                check(if(result is HealthResult.Success) state is HealthUiState.Success else state is HealthUiState.Error)
                check(fake.calls.size==1)
            } finally {test.runOnMainSync {store.clear()}}
        }
        return "PASS $passed health Android checks: real JSON mapper and injected fake ViewModel success/error; no HTTP"
    }
}
```

### app/src/androidTest/java/ua/chyzhevskyi/ohmlette/history/HistoryInstrumentation.kt

```kotlin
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
```

### app/src/androidTest/java/ua/chyzhevskyi/ohmlette/history/HistoryUiHarness.kt

```kotlin
package ua.chyzhevskyi.ohmlette.history

import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import java.io.File

/** Exercises actual Compose accessibility nodes and saves actual device screenshots. */
class HistoryUiHarness(private val test: Instrumentation) {
    private val automation get() = test.uiAutomation
    private val out = File(test.targetContext.getExternalFilesDir(null), "lab4-tests").apply { mkdirs() }
    private fun nodes(root: AccessibilityNodeInfo? = automation.rootInActiveWindow): List<AccessibilityNodeInfo> {
        if(root == null) return emptyList()
        return buildList { add(root); for(i in 0 until root.childCount) addAll(nodes(root.getChild(i))) }
    }
    private fun find(text: String) = nodes().firstOrNull { it.text?.toString()?.lines()?.contains(text) == true }
    private fun await(text: String, timeout: Long = 60000) {
        val end = SystemClock.uptimeMillis() + timeout
        var forward = true
        while(SystemClock.uptimeMillis() < end) {
            if(find(text) != null) return
            if(text != "Wait" && find("Wait") != null) tap("Wait")
            val scroll = nodes().firstOrNull { it.isScrollable }
            if(scroll != null && !scroll.performAction(if(forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) forward = !forward
            SystemClock.sleep(500)
        }
        error("Missing '$text': " + nodes().mapNotNull { it.text }.joinToString(" | "))
    }
    private fun tap(text: String) {
        await(text)
        find(text)?.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id)
        SystemClock.sleep(250)
        var clicked=false
        repeat(3) {
            if(!clicked) {
                var node=find(text)
                while(node != null && !node.isClickable) node=node.parent
                clicked=node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
                if(!clicked) {SystemClock.sleep(500);await(text)}
            }
        }
        check(clicked) { "Cannot click $text" }
        SystemClock.sleep(400)
    }
    private fun setField(index: Int, value: String) {
        var fields = nodes().filter { it.isEditable }
        val end = SystemClock.uptimeMillis()+60000
        while(fields.size <= index && SystemClock.uptimeMillis()<end) {
            nodes().firstOrNull { it.isScrollable }?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
            SystemClock.sleep(200)
            fields = nodes().filter { it.isEditable }
        }
        check(fields.size > index) { "Fields: ${nodes().map { "${it.className}: ${it.text}" }}" }
        fields[index].performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id)
        check(fields[index].performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        }))
        SystemClock.sleep(250)
    }
    private fun snap(name: String) {
        SystemClock.sleep(450)
        val bitmap = automation.takeScreenshot() ?: error("Screenshot unavailable")
        File(out, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
    private fun home() { tap("← Інструменти") }
    fun run(mode: String): String {
        val intent = test.targetContext.packageManager.getLaunchIntentForPackage(test.targetContext.packageName)!!
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        test.startActivitySync(intent)
        // A slow emulator can leave a system ANR dialog over the application.
        // Wait for the system process rather than recording the dialog as app UI.
        find("Wait")?.let { tap("Wait") }
        await("Ohmlette")
        if(mode == "ui-dump") return nodes().joinToString("\n") { "${it.className}: ${it.text}" }
        if(mode == "ui-lab5-history") {
            tap("04 / Історія");await("Записів: 3 · новіші зверху");snap("s4_lab5")
            tap("BZX84C2V4LT1G");await("Статус запиту: готово · AI-дані: неперевірено")
            return "PASS lab5 regression: three SQLite records and new card details after process restart"
        }
        if(mode == "ui-lab5-baseline" || mode == "ui-lab5") {
            tap("03 / Даташити"); setField(0, "http://127.0.0.1:8000")
            tap("Перевірити backend"); await("Backend доступний · multinomial-naive-bayes-v1")
            snap(if(mode == "ui-lab5-baseline") "b1_lab5" else "s1_lab5")
            setField(0, "http://127.0.0.1:8001"); tap("Перевірити backend")
            val end=SystemClock.uptimeMillis()+20000
            while(SystemClock.uptimeMillis()<end && !nodes().any { it.text?.toString()?.startsWith("Backend недоступний") == true }) SystemClock.sleep(200)
            check(nodes().any { it.text?.toString()?.startsWith("Backend недоступний") == true })
            snap(if(mode == "ui-lab5-baseline") "b2_lab5" else "s2_lab5")
            if(mode == "ui-lab5") { tap("Повторити перевірку"); await("Backend недоступний: немає з’єднання. Перевірте адресу та запуск сервера.") }
            setField(0, "http://127.0.0.1:8000"); tap("Перевірити backend")
            await("Backend доступний · multinomial-naive-bayes-v1")
            if(mode == "ui-lab5") {
                tap("Створити картку")
                await("Запит завершено й автоматично збережено в історії. AI-дані залишаються неперевіреними.",90000)
                snap("s3_lab5"); home(); tap("04 / Історія"); await("Записів: 3 · новіші зверху"); snap("s4_lab5")
            }
            return "PASS $mode: health success/error, reset and recovery" + if(mode == "ui-lab5") "; retry, POST card and SQLite regression" else " (baseline behavior checks)"
        }
        if(mode == "ui-create" || mode == "ui-continue") {
            if(mode == "ui-create") {
                tap("04 / Історія")
                await("Історія порожня. Створіть картку даташита — успішний результат збережеться автоматично.")
                snap("s1_lab4")
                home()
            }
            tap("03 / Даташити")
            setField(0, "http://127.0.0.1:8000")
            val parts = if(mode == "ui-create") listOf("BZX84C2V4LT1G", "BZX84C2V7LT1G", "BZX84C2V7LT1G") else listOf("BZX84C2V7LT1G", "BZX84C2V7LT1G")
            for(part in parts) {
                setField(1, part)
                tap("Створити картку")
                await("Запит завершено й автоматично збережено в історії. AI-дані залишаються неперевіреними.", 90000)
            }
            home(); tap("04 / Історія"); await("Записів: 3 · новіші зверху"); snap("s2_lab4")
            tap("BZX84C2V4LT1G")
            await("Статус запиту: готово · AI-дані: неперевірено")
            snap("s3_lab4")
            return "PASS ui-create: empty, two different inputs, repeated query appends, own details; screenshots $out"
        }
        if(mode == "ui-restart") {
            tap("04 / Історія"); await("Записів: 3 · новіші зверху"); snap("s4_lab4")
            tap("BZX84C2V4LT1G"); tap("Видалити запис"); await("Видалити запис?"); snap("s5_lab4")
            tap("Залишити"); await("Статус запиту: готово · AI-дані: неперевірено")
            tap("Видалити запис"); tap("Видалити"); await("Записів: 2 · новіші зверху"); snap("s6_lab4")
            return "PASS ui-restart: persisted records, cancel deletion, confirm deletion"
        }
        if(mode == "ui-verify-delete") {
            tap("04 / Історія"); await("Записів: 2 · новіші зверху")
            check(find("BZX84C2V4LT1G") == null)
            home(); tap("03 / Даташити"); setField(0, "http://127.0.0.1:8001"); tap("Створити картку")
            val end = SystemClock.uptimeMillis() + 20000
            while(SystemClock.uptimeMillis() < end && !nodes().any { it.text?.toString()?.contains("connect", true) == true }) SystemClock.sleep(150)
            check(nodes().any { it.text?.toString()?.contains("connect", true) == true })
            snap("s7_lab4")
            home(); tap("04 / Історія"); await("Записів: 2 · новіші зверху")
            home(); tap("03 / Даташити"); setField(0, "http://127.0.0.1:8000"); tap("Перевірити backend")
            val health = SystemClock.uptimeMillis()+15000
            while(SystemClock.uptimeMillis()<health && !nodes().any { it.text?.toString()?.startsWith("Backend доступний") == true }) SystemClock.sleep(150)
            check(nodes().any { it.text?.toString()?.startsWith("Backend доступний") == true })
            return "PASS ui-verify-delete: deletion survives force-stop, failed network adds nothing, lab3 health works"
        }
        error("Unknown UI mode")
    }
}
```

### app/src/debug/AndroidManifest.xml

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application android:usesCleartextTraffic="true"/>
</manifest>
```

### app/src/main/AndroidManifest.xml

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-permission android:name="android.permission.INTERNET"/>
    <application android:label="Ohmlette" android:theme="@android:style/Theme.Material.Light.NoActionBar" android:allowBackup="false" android:supportsRtl="true">
        <activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>
    </application>
</manifest>
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/Engineering.kt

```kotlin
package ua.chyzhevskyi.ohmlette

import java.util.Locale
import kotlin.math.*

object Engineering {
    val prefixes = linkedMapOf("п" to -12, "н" to -9, "мк" to -6, "м" to -3, "без префікса" to 0, "к" to 3, "М" to 6, "Г" to 9)
    fun parse(text: String): Double {
        val match = Regex("^([+-]?(?:\\d+(?:[.,]\\d*)?|[.,]\\d+)(?:[eE][+-]?\\d+)?)([pnumkMGµμ]?)$").matchEntire(text.trim())
            ?: error("Введіть число, наприклад 4,7 або 4.7k")
        val exponent = mapOf("" to 0, "p" to -12, "n" to -9, "u" to -6, "µ" to -6, "μ" to -6, "m" to -3, "k" to 3, "M" to 6, "G" to 9).getValue(match.groupValues[2])
        return (match.groupValues[1].replace(',', '.').toDouble() * 10.0.pow(exponent)).also { require(it.isFinite()) { "Число завелике" } }
    }
    fun convert(text: String, from: Int, to: Int): Double = (parse(text) * 10.0.pow(from - to)).also {
        require(it.isFinite()) { "Результат завеликий" }
    }
    fun format(value: Double) = String.format(Locale.US, "%.8g", value)
    data class Nominal(val resistance: Double, val errorPercent: Double)
    private val e12 = listOf(10,12,15,18,22,27,33,39,47,56,68,82)
    private val e24 = listOf(10,11,12,13,15,16,18,20,22,24,27,30,33,36,39,43,47,51,56,62,68,75,82,91)
    private val e96 = listOf(100,102,105,107,110,113,115,118,121,124,127,130,133,137,140,143,147,150,154,158,162,165,169,174,178,182,187,191,196,200,205,210,215,221,226,232,237,243,249,255,261,267,274,280,287,294,301,309,316,324,332,340,348,357,365,374,383,392,402,412,422,432,442,453,464,475,487,499,511,523,536,549,562,576,590,604,619,634,649,665,681,698,715,732,750,768,787,806,825,845,866,887,909,931,953,976)
    fun nearest(target: Double, series: Int): List<Nominal> {
        require(target.isFinite() && target in 1e-9..1e15) { "Опір має бути від 1 нОм до 1 ПОм" }
        val base = when(series) { 12 -> e12.map { it / 10.0 }; 24 -> e24.map { it / 10.0 }; 96 -> e96.map { it / 100.0 }; else -> error("Невідомий ряд") }
        val decade = floor(log10(target)).toInt()
        return (decade-1..decade+1).flatMap { d -> base.map { it * 10.0.pow(d) } }
            .sortedBy { abs(it-target) }.take(3).map { Nominal(it, (it-target)/target*100) }
    }
}
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/MainActivity.kt

```kotlin
package ua.chyzhevskyi.ohmlette

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ua.chyzhevskyi.ohmlette.datasheets.DatasheetScreen
import ua.chyzhevskyi.ohmlette.history.HistoryScreen
import ua.chyzhevskyi.ohmlette.history.HistoryViewModel
import androidx.lifecycle.ViewModelProvider
import ua.chyzhevskyi.ohmlette.datasheets.health.HealthComposition
import ua.chyzhevskyi.ohmlette.datasheets.health.presentation.HealthViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val history = ViewModelProvider(this)[HistoryViewModel::class.java]
        val health = ViewModelProvider(this,HealthComposition.factory())[HealthViewModel::class.java]
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF006B58), background = Color(0xFFF7F9F5))) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Ohmlette(history,health) }
            }
        }
    }
}

@Composable private fun Ohmlette(history: HistoryViewModel, health: HealthViewModel) {
    var screen by rememberSaveable { mutableStateOf("home") }
    BackHandler(screen != "home") { screen = "home" }
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        if (screen != "home") TextButton(onClick = { screen = "home" }) { Text("← Інструменти") }
        Text("Ohmlette", style = MaterialTheme.typography.headlineLarge)
        when (screen) {
            "home" -> {
                Text("Розрахунки під рукою", style = MaterialTheme.typography.titleMedium)
                Tool("01 / Одиниці", "Перерахунок інженерних префіксів", { screen = "units" })
                Tool("02 / Номінали", "Найближчі резистори E12 · E24 · E96", { screen = "resistors" })
                Tool("03 / Даташити", "PDF → AI-класифікація → чернетка картки", { screen = "datasheets" })
                Tool("04 / Історія", "Попередні запити та результати офлайн", { screen = "history" })
                Text("Далі: резисторні мережі, допуски та RC-фільтри.", style = MaterialTheme.typography.bodyMedium)
            }
            "units" -> Units()
            "resistors" -> Resistors()
            "datasheets" -> DatasheetScreen(history,health)
            "history" -> HistoryScreen(history)
        }
    }
}
@Composable private fun Tool(title: String, subtitle: String, action: () -> Unit) {
    ElevatedCard(onClick = action, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(subtitle)
        }
    }
}
@Composable private fun Choice(label: String, options: List<String>, selected: String, change: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Box {
            OutlinedButton(onClick = { expanded = true }) { Text("$selected ▾") }
            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                options.forEach { value -> DropdownMenuItem(text = { Text(value) }, onClick = { change(value); expanded = false }) }
            }
        }
    }
}
@Composable private fun Units() {
    var input by rememberSaveable { mutableStateOf("1") }
    var from by rememberSaveable { mutableStateOf("М") }
    var to by rememberSaveable { mutableStateOf("п") }
    var unit by rememberSaveable { mutableStateOf("Ом") }
    Text("Інженерні одиниці", style = MaterialTheme.typography.headlineSmall)
    Choice("Величина", listOf("Ом", "Ф", "Гн", "В", "А", "Гц", "с"), unit) { unit = it }
    OutlinedTextField(input, { input = it }, label = { Text("Значення") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Text("Тут вводьте число без префікса. Масштаб оберіть нижче.")
    Choice("З префікса", Engineering.prefixes.keys.toList(), from) { from = it }
    Choice("У префікс", Engineering.prefixes.keys.toList(), to) { to = it }
    val result = runCatching {
        require(!input.any { it.isLetter() && it != 'e' && it != 'E' || it == 'µ' || it == 'μ' }) { "Оберіть префікс окремо" }
        Engineering.convert(input, Engineering.prefixes.getValue(from), Engineering.prefixes.getValue(to))
    }
    Result(result.map { Engineering.format(it) + " " + (if(to == "без префікса") "" else to) + unit })
    Text("Результат = значення × 10^(степінь початкового префікса − степінь кінцевого).")
}
@Composable private fun Resistors() {
    var input by rememberSaveable { mutableStateOf("4.7k") }
    var series by rememberSaveable { mutableStateOf("E24") }
    Text("Підбір номіналів", style = MaterialTheme.typography.headlineSmall)
    OutlinedTextField(input, { input = it }, label = { Text("Потрібний опір, Ом") }, supportingText = { Text("Наприклад: 4700, 4.7k, 2.2M. m і M відрізняються.") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Choice("Стандартний ряд", listOf("E12", "E24", "E96"), series) { series = it }
    val result = runCatching { Engineering.nearest(Engineering.parse(input), series.drop(1).toInt()) }
    result.onSuccess { values -> values.forEachIndexed { index, nominal ->
        Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(18.dp)) {
            Text(if(index == 0) "Найближчий номінал" else "Альтернатива", style = MaterialTheme.typography.labelLarge)
            Text("${Engineering.format(nominal.resistance)} Ом", style = MaterialTheme.typography.titleLarge)
            Text("Відхилення: ${Engineering.format(nominal.errorPercent)} %")
        } }
    } }.onFailure { Text(it.message ?: "Перевірте значення", color = MaterialTheme.colorScheme.error) }
    Text("Відхилення = (номінал − потрібний опір) / потрібний опір × 100%. Це відхилення номіналу, а не допуск резистора.")
}
@Composable private fun Result(result: kotlin.Result<String>) {
    Card(Modifier.fillMaxWidth()) { Text(result.getOrElse { it.message ?: "Перевірте введення" }, Modifier.padding(20.dp), style = MaterialTheme.typography.titleLarge, color = if(result.isFailure) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
}
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/datasheets/BackendHealthClient.kt

```kotlin
package ua.chyzhevskyi.ohmlette.datasheets

import java.net.HttpURLConnection
import java.net.URI

class HealthHttpException(val code: Int) : Exception("Backend повернув HTTP $code")
class HealthResponseException : Exception("Некоректна відповідь backend")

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
            if(code != 200) throw HealthHttpException(code)
            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(4097)
                var size = 0
                while(size < buffer.size) {
                    val read = reader.read(buffer, size, buffer.size-size)
                    if(read < 0) break
                    size += read
                }
                if(size > 4096) throw HealthResponseException()
                String(buffer, 0, size)
            }
            return text
        } finally { connection.disconnect() }
    }
}
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/datasheets/DatasheetScreen.kt

```kotlin
package ua.chyzhevskyi.ohmlette.datasheets

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import ua.chyzhevskyi.ohmlette.history.HistoryViewModel
import ua.chyzhevskyi.ohmlette.history.CardValidator
import ua.chyzhevskyi.ohmlette.datasheets.health.presentation.*

private val requests = Executors.newSingleThreadExecutor()
private val main = Handler(Looper.getMainLooper())
private const val LIMIT = 15 * 1024 * 1024

private fun createCard(endpoint: String, part: String, link: String, file: Uri?, context: Context): JSONObject {
    val url = URL(endpoint.trim().trimEnd('/') + "/v1/cards")
    require(url.protocol in listOf("http", "https") && url.host.isNotBlank()) { "Перевірте адресу backend" }
    val payload = JSONObject().put("partNumber", part.trim())
    if (file != null) {
        val bytes = context.contentResolver.openInputStream(file)?.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while(true) {
                val count = input.read(buffer)
                if(count < 0) break
                require(output.size() + count <= LIMIT) { "Файл має бути до 15 МіБ" }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: error("Не вдалося відкрити файл")
        require(bytes.size <= LIMIT) { "Файл має бути до 15 МіБ" }
        payload.put("pdfBase64", Base64.encodeToString(bytes, Base64.NO_WRAP))
    } else payload.put("url", link.trim())
    val connection = url.openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "POST"
        connection.connectTimeout = 10000
        connection.readTimeout = 90000
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val body = (if(code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() } ?: error("Порожня відповідь")
        val result = JSONObject(body)
        require(code in 200..299) { result.optString("error", "Помилка HTTP $code") }
        CardValidator.validate(result, part)
        return result
    } finally { connection.disconnect() }
}

@Composable fun DatasheetScreen(history: HistoryViewModel, health: HealthViewModel) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("backend", Context.MODE_PRIVATE) }
    var endpoint by rememberSaveable { mutableStateOf(prefs.getString("url", "http://10.0.2.2:8000")!!) }
    var link by rememberSaveable { mutableStateOf("https://www.onsemi.com/pdf/datasheet/bzx84c2v4lt1-d.pdf") }
    var part by rememberSaveable { mutableStateOf("BZX84C2V4LT1G") }
    var file by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var card by remember { mutableStateOf<JSONObject?>(null) }
    var cardEndpoint by remember { mutableStateOf("") }
    val checking = health.state is HealthUiState.Loading
    var alive by remember { mutableStateOf(true) }
    DisposableEffect(Unit) { alive = true; onDispose { alive = false } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> file = uri; card = null }
    Text("Картка даташита", style = MaterialTheme.typography.headlineSmall)
    Text("Навчальний MVP: PDF обробляється на твоєму ПК. Без хмарного AI.")
    OutlinedTextField(endpoint, { endpoint = it; health.endpointChanged(it) }, label = { Text("Адреса backend") }, supportingText = { Text("Емулятор: 10.0.2.2:8000. Через adb reverse: 127.0.0.1:8000.") }, enabled = !busy && !checking, modifier = Modifier.fillMaxWidth())
    HealthPanel(endpoint,busy,health)
    OutlinedTextField(part, { part = it; card = null }, label = { Text("Точний артикул") }, enabled = !busy, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(link, { link = it; file = null; card = null }, label = { Text("HTTPS-посилання на PDF") }, enabled = !busy, modifier = Modifier.fillMaxWidth())
    OutlinedButton(onClick = { picker.launch(arrayOf("application/pdf")) }, enabled = !busy) { Text(if(file == null) "Обрати PDF на телефоні" else "Обрано PDF · змінити") }
    if(file != null) TextButton(onClick = { file = null }, enabled = !busy) { Text("Використати посилання замість файла") }
    Button(onClick = {
        busy = true; error = null; card = null
        val address = endpoint; val number = part; val source = link; val chosen = file
        prefs.edit().putString("url", address).apply()
        requests.execute {
            val outcome = runCatching {
                createCard(address, number, source, chosen, context.applicationContext).also { result ->
                    history.recordSuccess(number, chosen != null, source, result)
                }
            }
            main.post {
                if(alive) {
                    busy = false
                    outcome.onSuccess { card = it; cardEndpoint = address.trim() }.onFailure { error = it.message ?: "Не вдалося з'єднатися з backend" }
                }
            }
        }
    }, enabled = !busy && !checking && part.isNotBlank() && (file != null || link.isNotBlank())) { Text("Створити картку") }
    if(busy) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Завантаження PDF та аналіз…") }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    card?.let { result ->
        Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(result.getString("partNumber"), style = MaterialTheme.typography.titleLarge)
            Text("${result.getJSONObject("classification").getString("label")} · неперевірено")
            Text(result.getString("summary"))
            if(!result.getBoolean("partFound")) Text("Артикул у тексті не знайдено. Не використовуйте картку як підтвердження параметрів.")
            val evidence = result.getJSONArray("evidence")
            for(i in 0 until evidence.length()) {
                val item = evidence.getJSONObject(i)
                Text("Сторінка ${item.getInt("page")}", style = MaterialTheme.typography.titleMedium)
                Text(item.getString("quote"))
                TextButton(onClick = {
                    val uri = Uri.parse(cardEndpoint.trimEnd('/') + "/documents/" + result.getString("documentId") + ".pdf#page=" + item.getInt("page"))
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }.onFailure { error = "Немає програми для відкриття PDF" }
                }) { Text("Відкрити PDF") }
            }
            val limitations = result.getJSONArray("limitations")
            for(i in 0 until limitations.length()) Text(limitations.getString(i), style = MaterialTheme.typography.bodySmall)
            Text("Запит завершено й автоматично збережено в історії. AI-дані залишаються неперевіреними.", style = MaterialTheme.typography.bodySmall)
        } }
    }
}
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/datasheets/health/HealthComposition.kt

```kotlin
package ua.chyzhevskyi.ohmlette.datasheets.health

import android.os.Handler
import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import ua.chyzhevskyi.ohmlette.datasheets.health.data.RealHealthRepository
import ua.chyzhevskyi.ohmlette.datasheets.health.domain.*
import ua.chyzhevskyi.ohmlette.datasheets.health.presentation.HealthViewModel

/** The only real/fake selection point. No HTTP construction in health UI or ViewModel. */
object HealthComposition {
    fun factory(repository: HealthRepository = RealHealthRepository()): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass == HealthViewModel::class.java)
            val worker=Executors.newSingleThreadExecutor()
            val handler=Handler(Looper.getMainLooper())
            @Suppress("UNCHECKED_CAST")
            return HealthViewModel(CheckHealth(repository),worker,Executor {handler.post(it)}) {worker.shutdown()} as T
        }
    }
}
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/datasheets/health/data/FakeHealthRepository.kt

```kotlin
package ua.chyzhevskyi.ohmlette.datasheets.health.data

import ua.chyzhevskyi.ohmlette.datasheets.health.domain.*

/** Explicit deterministic fake; the production composition root selects Real. */
class FakeHealthRepository(var result: HealthResult = HealthResult.Success(ServerHealth("fake-model"))) : HealthRepository {
    val calls=mutableListOf<String>()
    override fun check(endpoint: String): HealthResult { calls += endpoint; return result }
}
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/datasheets/health/data/HealthMapper.kt

```kotlin
package ua.chyzhevskyi.ohmlette.datasheets.health.data

import ua.chyzhevskyi.ohmlette.datasheets.health.domain.*

data class HealthDto(val status: String?, val ai: String?)
object HealthMapper {
    fun map(dto: HealthDto): HealthResult = if(dto.status == "ok")
        HealthResult.Success(ServerHealth(dto.ai ?: "status: ok"))
    else HealthResult.Failure(HealthFailure.InvalidResponse)
}
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/datasheets/health/data/RealHealthRepository.kt

```kotlin
package ua.chyzhevskyi.ohmlette.datasheets.health.data

import org.json.JSONObject
import ua.chyzhevskyi.ohmlette.datasheets.BackendHealthClient
import ua.chyzhevskyi.ohmlette.datasheets.HealthHttpException
import ua.chyzhevskyi.ohmlette.datasheets.HealthResponseException
import ua.chyzhevskyi.ohmlette.datasheets.health.domain.*
import java.io.IOException
import java.net.SocketTimeoutException

object HealthJson {
    fun decode(body: String): HealthDto {
        val json=JSONObject(body)
        val status=json.opt("status") as? String
        val ai=if(json.has("ai")) json.get("ai") as? String
            ?: throw HealthResponseException() else null
        return HealthDto(status,ai)
    }
}

class RealHealthRepository(
    private val fetch: (String) -> String = BackendHealthClient()::check,
    private val decode: (String) -> HealthDto = HealthJson::decode
) : HealthRepository {
    override fun check(endpoint: String): HealthResult = try {
        val body=fetch(endpoint)
        val dto=try { decode(body) } catch(_: Exception) { throw HealthResponseException() }
        HealthMapper.map(dto)
    } catch(error: Exception) { HealthResult.Failure(category(error)) }

    companion object {
        fun category(error: Exception) = when(error) {
            is SocketTimeoutException -> HealthFailure.Timeout
            is HealthHttpException -> HealthFailure.Server
            is HealthResponseException -> HealthFailure.InvalidResponse
            is IOException -> HealthFailure.Network
            else -> HealthFailure.Unexpected
        }
    }
}
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/datasheets/health/domain/Health.kt

```kotlin
package ua.chyzhevskyi.ohmlette.datasheets.health.domain

import java.net.URI

data class ServerHealth(val model: String)
enum class HealthFailure { InvalidInput, Network, Timeout, Server, InvalidResponse, Unexpected }
sealed interface HealthResult {
    data class Success(val health: ServerHealth) : HealthResult
    data class Failure(val reason: HealthFailure) : HealthResult
}
fun interface HealthRepository { fun check(endpoint: String): HealthResult }

class CheckHealth(private val repository: HealthRepository) {
    operator fun invoke(endpoint: String): HealthResult {
        val normalized = endpoint.trim().trimEnd('/')
        val valid = runCatching {
            val uri=URI(normalized)
            uri.scheme in listOf("http","https") && !uri.host.isNullOrBlank() &&
                uri.userInfo == null && uri.query == null && uri.fragment == null && uri.port in -1..65535
        }.getOrDefault(false)
        if(!valid) return HealthResult.Failure(HealthFailure.InvalidInput)
        return try { repository.check(normalized) }
        catch(_: Exception) { HealthResult.Failure(HealthFailure.Unexpected) }
    }
}
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/datasheets/health/presentation/HealthController.kt

```kotlin
package ua.chyzhevskyi.ohmlette.datasheets.health.presentation

import java.util.concurrent.Executor
import ua.chyzhevskyi.ohmlette.datasheets.health.domain.*

sealed interface HealthUiState {
    data object Idle : HealthUiState
    data class Loading(val endpoint: String) : HealthUiState
    data class Success(val endpoint: String, val health: ServerHealth) : HealthUiState
    data class Error(val endpoint: String, val reason: HealthFailure) : HealthUiState
}

/** State transitions; caller and delivery executor serialize mutations on the UI thread. */
class HealthController(
    private val checkHealth: CheckHealth,
    private val worker: Executor,
    private val delivery: Executor,
    private val changed: (HealthUiState) -> Unit = {}
) {
    var state: HealthUiState = HealthUiState.Idle; private set
    private var endpoint = ""
    private var generation = 0
    private var active = true
    private fun update(value: HealthUiState) { state=value; changed(value) }
    fun endpointChanged(value: String) {
        if(endpoint != value) { endpoint=value; generation++; update(HealthUiState.Idle) }
    }
    fun check(value: String) {
        if(!active || state is HealthUiState.Loading) return
        endpoint=value
        val token=++generation
        update(HealthUiState.Loading(value))
        worker.execute {
            val result=checkHealth(value)
            delivery.execute {
                if(active && token == generation) update(when(result) {
                    is HealthResult.Success -> HealthUiState.Success(value,result.health)
                    is HealthResult.Failure -> HealthUiState.Error(value,result.reason)
                })
            }
        }
    }
    fun retry() {
        val failed=state as? HealthUiState.Error ?: return
        check(failed.endpoint)
    }
    fun close() { active=false; generation++ }
}

fun healthErrorMessage(reason: HealthFailure): String = when(reason) {
    HealthFailure.InvalidInput -> "Backend недоступний: вкажіть HTTP(S)-адресу без пароля та параметрів."
    HealthFailure.Network -> "Backend недоступний: немає з’єднання. Перевірте адресу та запуск сервера."
    HealthFailure.Timeout -> "Backend недоступний: час очікування вичерпано."
    HealthFailure.Server -> "Backend недоступний: сервер повернув помилку HTTP."
    HealthFailure.InvalidResponse -> "Backend недоступний: некоректна відповідь /health."
    HealthFailure.Unexpected -> "Backend недоступний: не вдалося виконати перевірку."
}
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/datasheets/health/presentation/HealthPanel.kt

```kotlin
package ua.chyzhevskyi.ohmlette.datasheets.health.presentation

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.ui.Modifier

@Composable fun HealthPanel(endpoint: String, blocked: Boolean, viewModel: HealthViewModel) {
    LaunchedEffect(endpoint) { viewModel.endpointChanged(endpoint) }
    val state=viewModel.state
    val loading=state is HealthUiState.Loading
    OutlinedButton(onClick={viewModel.check(endpoint)},enabled=!blocked && !loading && endpoint.isNotBlank()) {
        Text(if(loading) "Перевіряю…" else "Перевірити backend")
    }
    when(state) {
        HealthUiState.Idle -> Unit
        is HealthUiState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
        is HealthUiState.Success -> Text("Backend доступний · ${state.health.model}",color=MaterialTheme.colorScheme.primary)
        is HealthUiState.Error -> {
            Text(healthErrorMessage(state.reason),color=MaterialTheme.colorScheme.error)
            OutlinedButton(onClick={viewModel.retry()},enabled=!blocked) { Text("Повторити перевірку") }
        }
    }
}
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/datasheets/health/presentation/HealthViewModel.kt

```kotlin
package ua.chyzhevskyi.ohmlette.datasheets.health.presentation

import androidx.lifecycle.ViewModel
import androidx.compose.runtime.*
import java.util.concurrent.Executor
import ua.chyzhevskyi.ohmlette.datasheets.health.domain.CheckHealth

class HealthViewModel(useCase: CheckHealth, worker: Executor, delivery: Executor, private val release: () -> Unit) : ViewModel() {
    var state by mutableStateOf<HealthUiState>(HealthUiState.Idle); private set
    private val controller=HealthController(useCase,worker,delivery) {state=it}
    fun endpointChanged(endpoint: String) = controller.endpointChanged(endpoint)
    fun check(endpoint: String) = controller.check(endpoint)
    fun retry() = controller.retry()
    override fun onCleared() { controller.close(); release() }
}
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/history/CardValidator.kt

```kotlin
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
        require(classification.getString("type") in setOf("diode", "resistor", "capacitor", "inductor", "unknown"))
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
        card.getJSONArray("parameters")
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
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/history/HistoryDao.kt

```kotlin
package ua.chyzhevskyi.ohmlette.history

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class HistoryRecord(
    val id: String, val createdAt: Long, val partNumber: String,
    val sourceKind: String, val sourceSummary: String,
    val resultSummary: String, val resultJson: String, val status: String = "ready"
)

class HistoryDao(context: Context, databaseName: String = "ohmlette-history.db") : SQLiteOpenHelper(context.applicationContext, databaseName, null, 1) {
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
            status TEXT NOT NULL CHECK(status = 'ready'))""")
        db.execSQL("CREATE INDEX history_time ON history(created_at DESC, sequence DESC)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Потрібна явна міграція історії $oldVersion → $newVersion")
    }
    fun insert(record: HistoryRecord) {
        val values = ContentValues().apply {
            put("id", record.id); put("created_at", record.createdAt)
            put("part_number", record.partNumber); put("source_kind", record.sourceKind)
            put("source_summary", record.sourceSummary); put("result_summary", record.resultSummary)
            put("result_json", record.resultJson); put("status", record.status)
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
                    text("result_summary"), text("result_json"), text("status")
                ))
            }
        }
    }
    fun delete(id: String) { writableDatabase.delete("history", "id = ?", arrayOf(id)) }
}
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/history/HistoryRepository.kt

```kotlin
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
    fun close() = dao.close()
}
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/history/HistoryScreen.kt

```kotlin
package ua.chyzhevskyi.ohmlette.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun timestamp(time: Long) = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault()).format(Date(time))

@Composable fun HistoryScreen(viewModel: HistoryViewModel) {
    var deleting by remember { mutableStateOf<HistoryRecord?>(null) }
    LaunchedEffect(Unit) { viewModel.load() }
    BackHandler(viewModel.selected != null) { viewModel.closeDetails() }
    Text("Історія даташитів", style = MaterialTheme.typography.headlineSmall)
    if(viewModel.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
    viewModel.error?.let {
        Text(it, color = MaterialTheme.colorScheme.error)
        TextButton(onClick = { viewModel.load() }) { Text("Повторити") }
    }
    val selected = viewModel.selected
    if(selected != null) {
        TextButton(onClick = { viewModel.closeDetails() }) { Text("← До списку") }
        Text("Історичний результат від ${timestamp(selected.createdAt)}")
        Text(selected.partNumber, style = MaterialTheme.typography.titleLarge)
        Text("Статус запиту: готово · AI-дані: неперевірено")
        Text("Джерело: ${selected.sourceSummary}")
        val card = runCatching { JSONObject(selected.resultJson) }.getOrNull()
        if(card == null) Text("Не вдалося прочитати збережений результат", color = MaterialTheme.colorScheme.error)
        else {
            Text(selected.resultSummary, style = MaterialTheme.typography.titleMedium)
            Text(card.optString("summary"))
            if(!card.optBoolean("partFound")) Text("Артикул не знайдено в документі")
            val evidence = card.getJSONArray("evidence")
            for(i in 0 until evidence.length()) {
                val item = evidence.getJSONObject(i)
                Text("Сторінка ${item.getInt("page")}", style = MaterialTheme.typography.titleMedium)
                Text(item.getString("quote"))
            }
            Text("Текст картки доступний офлайн. Сам PDF на телефон не зберігається.", style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(onClick = { deleting = selected }, enabled = !viewModel.loading) { Text("Видалити запис") }
    } else if(!viewModel.loading && viewModel.records.isEmpty() && viewModel.error == null) {
        Text("Історія порожня. Створіть картку даташита — успішний результат збережеться автоматично.")
    } else {
        Text("Записів: ${viewModel.records.size} · новіші зверху")
        viewModel.records.forEach { record ->
            OutlinedCard(onClick = { viewModel.open(record.id) }, enabled = !viewModel.loading, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(record.partNumber, style = MaterialTheme.typography.titleMedium)
                    Text(timestamp(record.createdAt))
                    Text("${record.resultSummary} · готово · неперевірено")
                    Text(record.sourceSummary, maxLines = 2, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    deleting?.let { record ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Видалити запис?") },
            text = { Text("${record.partNumber}, ${timestamp(record.createdAt)}. Цю дію не можна скасувати.") },
            confirmButton = { TextButton(onClick = { deleting = null; viewModel.delete(record.id) }) { Text("Видалити") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Залишити") } })
    }
}
```

### app/src/main/java/ua/chyzhevskyi/ohmlette/history/HistoryViewModel.kt

```kotlin
package ua.chyzhevskyi.ohmlette.history

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import org.json.JSONObject
import java.util.concurrent.Executors

class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = HistoryRepository(HistoryDao(application))
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var active = true
    var records by mutableStateOf<List<HistoryRecord>>(emptyList()); private set
    var selected by mutableStateOf<HistoryRecord?>(null); private set
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set

    fun load() = execute { Update(records = repository.list(), updateSelection = true) }
    fun open(id: String) = execute {
        Update(selected = repository.get(id) ?: error("Запис більше не існує"), updateSelection = true)
    }
    fun closeDetails() { selected = null }
    fun delete(id: String) = execute {
        repository.delete(id)
        Update(records = repository.list(), updateSelection = true)
    }

    // Called from the network worker after a complete, successful response.
    // Persistence completes even if the screen leaves composition meanwhile.
    @Synchronized fun recordSuccess(part: String, isFile: Boolean, source: String, card: JSONObject): String {
        return repository.add(part, isFile, source, card).id
    }

    private fun execute(operation: () -> Update) {
        loading = true; error = null
        worker.execute {
            val outcome = runCatching { operation() }
            main.post {
                if(active) {
                    loading = false
                    outcome.onSuccess { update ->
                        update.records?.let { records = it }
                        if(update.updateSelection) selected = update.selected
                    }.onFailure { error = it.message ?: "Не вдалося прочитати історію" }
                }
            }
        }
    }

    private data class Update(val records: List<HistoryRecord>? = null, val selected: HistoryRecord? = null, val updateSelection: Boolean = false)
    override fun onCleared() {
        active = false
        worker.execute { repository.close() }
        worker.shutdown()
    }
}
```

### app/src/test/java/ua/chyzhevskyi/ohmlette/BackendHealthClientTest.kt

```kotlin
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
```

### app/src/test/java/ua/chyzhevskyi/ohmlette/EngineeringTest.kt

```kotlin
package ua.chyzhevskyi.ohmlette

import org.junit.Assert.*
import org.junit.Test

class EngineeringTest {
    @Test fun prefixesAreCaseSensitive() {
        assertEquals(0.001, Engineering.parse("1m"), 1e-12)
        assertEquals(1e6, Engineering.parse("1M"), 0.0)
        assertEquals(4700.0, Engineering.parse("4,7k"), 1e-9)
    }
    @Test fun megaToPico() { assertEquals(1e18, Engineering.convert("1", 6, -12), 0.0) }
    @Test fun crossesDecadeBoundary() { assertEquals(10.0, Engineering.nearest(9.9, 12).first().resistance, 1e-9) }
    @Test fun canonicalE96Nominal() { assertEquals(4990.0, Engineering.nearest(4990.0, 96).first().resistance, 1e-9) }
    @Test fun rejectsInvalidResistance() { assertTrue(runCatching { Engineering.nearest(-1.0, 24) }.isFailure) }
    @Test fun rejectsOverflow() { assertTrue(runCatching { Engineering.parse("1e999") }.isFailure) }
}
```

### app/src/test/java/ua/chyzhevskyi/ohmlette/HealthControllerTest.kt

```kotlin
package ua.chyzhevskyi.ohmlette

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.Executor
import ua.chyzhevskyi.ohmlette.datasheets.health.domain.*
import ua.chyzhevskyi.ohmlette.datasheets.health.data.*
import ua.chyzhevskyi.ohmlette.datasheets.health.presentation.*

class HealthControllerTest {
    private class Queue : Executor {
        val tasks=ArrayDeque<Runnable>()
        override fun execute(command: Runnable) { tasks.add(command) }
        fun run() { tasks.removeFirst().run() }
    }
    @Test fun idleLoadingSuccessWithoutNetwork() {
        val worker=Queue();val main=Queue();val fake=FakeHealthRepository()
        val controller=HealthController(CheckHealth(fake),worker,main)
        assertEquals(HealthUiState.Idle,controller.state)
        controller.check("http://localhost")
        assertTrue(controller.state is HealthUiState.Loading);assertTrue(fake.calls.isEmpty())
        worker.run();assertTrue(controller.state is HealthUiState.Loading)
        main.run();assertEquals(HealthUiState.Success("http://localhost",ServerHealth("fake-model")),controller.state)
    }
    @Test fun failureStateHasCategoryOnly() {
        val worker=Queue();val main=Queue()
        val controller=HealthController(CheckHealth(FakeHealthRepository(HealthResult.Failure(HealthFailure.Timeout))),worker,main)
        controller.check("http://localhost");worker.run();main.run()
        assertEquals(HealthUiState.Error("http://localhost",HealthFailure.Timeout),controller.state)
    }
    @Test fun duplicateClicksDoNotQueueAnotherRequest() {
        val worker=Queue();val controller=HealthController(CheckHealth(FakeHealthRepository()),worker,Queue())
        controller.check("http://localhost");controller.check("http://localhost")
        assertEquals(1,worker.tasks.size)
    }
    @Test fun changedInputDiscardsOldCompletion() {
        val worker=Queue();val main=Queue();val controller=HealthController(CheckHealth(FakeHealthRepository()),worker,main)
        controller.check("http://old");controller.endpointChanged("http://new");worker.run();main.run()
        assertEquals(HealthUiState.Idle,controller.state)
    }
    @Test fun closedControllerCannotDeliverOldResult() {
        val worker=Queue();val main=Queue();val controller=HealthController(CheckHealth(FakeHealthRepository()),worker,main)
        controller.check("http://localhost");controller.close();worker.run();main.run()
        assertTrue(controller.state is HealthUiState.Loading)
    }
    @Test fun everyErrorHasSafeUiMessage() {
        for(reason in HealthFailure.entries) {
            val text=healthErrorMessage(reason)
            assertTrue(text.startsWith("Backend недоступний"));assertFalse(text.contains("Exception"))
        }
    }
    @Test fun retryPreservesFailedInputAndCanRecover() {
        val worker=Queue();val main=Queue();val fake=FakeHealthRepository(HealthResult.Failure(HealthFailure.Network))
        val controller=HealthController(CheckHealth(fake),worker,main)
        controller.check("  http://localhost:8000/  ");worker.run();main.run()
        fake.result=HealthResult.Success(ServerHealth("recovered"))
        controller.retry();assertTrue(controller.state is HealthUiState.Loading)
        controller.retry();assertEquals(1,worker.tasks.size)
        worker.run();main.run()
        assertEquals(listOf("http://localhost:8000","http://localhost:8000"),fake.calls)
        assertEquals(HealthUiState.Success("  http://localhost:8000/  ",ServerHealth("recovered")),controller.state)
    }
    @Test fun retryIsOnlyForErrors() {
        val worker=Queue();val main=Queue();val controller=HealthController(CheckHealth(FakeHealthRepository()),worker,main)
        controller.retry();assertTrue(worker.tasks.isEmpty())
        controller.check("http://localhost");worker.run();main.run();controller.retry()
        assertTrue(worker.tasks.isEmpty())
    }
    @Test fun changedInputClearsRetrySnapshot() {
        val worker=Queue();val main=Queue();val fake=FakeHealthRepository(HealthResult.Failure(HealthFailure.Network))
        val controller=HealthController(CheckHealth(fake),worker,main)
        controller.check("http://old");worker.run();main.run()
        controller.endpointChanged("http://new");controller.retry()
        assertEquals(HealthUiState.Idle,controller.state);assertEquals(1,fake.calls.size)
    }
}
```

### app/src/test/java/ua/chyzhevskyi/ohmlette/HealthDomainTest.kt

```kotlin
package ua.chyzhevskyi.ohmlette

import org.junit.Assert.*
import org.junit.Test
import ua.chyzhevskyi.ohmlette.datasheets.health.domain.*
import ua.chyzhevskyi.ohmlette.datasheets.health.data.*
import ua.chyzhevskyi.ohmlette.datasheets.*
import java.io.IOException
import java.net.SocketTimeoutException

class HealthDomainTest {
    @Test fun mapsApiToDomain() {
        assertEquals(HealthResult.Success(ServerHealth("bayes")),HealthMapper.map(HealthDto("ok","bayes")))
    }
    @Test fun missingAiKeepsFallback() {
        assertEquals(HealthResult.Success(ServerHealth("status: ok")),HealthMapper.map(HealthDto("ok",null)))
    }
    @Test fun rejectsMissingOrWrongStatus() {
        for(status in listOf(null,"down","OK")) assertEquals(HealthResult.Failure(HealthFailure.InvalidResponse),HealthMapper.map(HealthDto(status,null)))
    }
    @Test fun validatesBeforeCallingDependency() {
        val fake=FakeHealthRepository(); val use=CheckHealth(fake)
        for(url in listOf("", "file:///a", "http://", "http://user:secret@localhost", "http://localhost?token=secret", "http://localhost#x"))
            assertEquals(HealthResult.Failure(HealthFailure.InvalidInput),use(url))
        assertTrue(fake.calls.isEmpty())
    }
    @Test fun normalizesEndpoint() {
        val fake=FakeHealthRepository();CheckHealth(fake)("  http://localhost:8000/  ")
        assertEquals(listOf("http://localhost:8000"),fake.calls)
    }
    @Test fun fakeCanFailWithoutNetwork() {
        val fake=FakeHealthRepository(HealthResult.Failure(HealthFailure.Network))
        assertEquals(fake.result,CheckHealth(fake)("http://localhost:8000"))
    }
    @Test fun mapsTechnicalErrorsWithoutTheirMessages() {
        val cases=listOf(SocketTimeoutException("secret") to HealthFailure.Timeout, IOException("secret") to HealthFailure.Network,
            HealthHttpException(503) to HealthFailure.Server, HealthResponseException() to HealthFailure.InvalidResponse,
            IllegalStateException("secret") to HealthFailure.Unexpected)
        for((error,expected) in cases) {
            val repository=RealHealthRepository(fetch={throw error},decode={error("must not decode")})
            assertEquals(HealthResult.Failure(expected),repository.check("unused"))
        }
    }
    @Test fun malformedBodyBecomesInvalidResponse() {
        val repo=RealHealthRepository(fetch={"broken"},decode={throw IllegalArgumentException("JSON")})
        assertEquals(HealthResult.Failure(HealthFailure.InvalidResponse),repo.check("unused"))
    }
    @Test fun unexpectedRepositoryExceptionIsControlled() {
        assertEquals(HealthResult.Failure(HealthFailure.Unexpected),CheckHealth(HealthRepository {error("secret")})("http://localhost"))
    }
}
```

### build.gradle.kts

```kotlin
plugins {
    id("com.android.application") version "9.2.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.10" apply false
}
```
