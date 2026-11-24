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
