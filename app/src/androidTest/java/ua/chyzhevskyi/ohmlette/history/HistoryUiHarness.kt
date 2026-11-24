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
    private fun find(text: String) = nodes().firstOrNull { it.text?.toString() == text }
    private fun await(text: String, timeout: Long = 15000) {
        val end = SystemClock.uptimeMillis() + timeout
        while(SystemClock.uptimeMillis() < end) {
            if(find(text) != null) return
            SystemClock.sleep(150)
        }
        error("Missing '$text': " + nodes().mapNotNull { it.text }.joinToString(" | "))
    }
    private fun tap(text: String) {
        await(text)
        find(text)?.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id)
        SystemClock.sleep(250)
        var node = find(text)
        while(node != null && !node.isClickable) node = node.parent
        check(node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) { "Cannot click $text" }
        SystemClock.sleep(400)
    }
    private fun setField(index: Int, value: String) {
        val fields = nodes().filter { it.className?.toString() == "android.widget.EditText" }
        check(fields.size > index) { "Fields: ${fields.map { it.text }}" }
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
    private fun home() { if(find("← Інструменти") != null) tap("← Інструменти") }
    fun run(mode: String): String {
        val intent = test.targetContext.packageManager.getLaunchIntentForPackage(test.targetContext.packageName)!!
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        test.startActivitySync(intent)
        await("Ohmlette")
        if(mode == "ui-dump") return nodes().joinToString("\n") { "${it.className}: ${it.text}" }
        if(mode == "ui-create") {
            tap("04 / Історія")
            await("Історія порожня. Створіть картку даташита — успішний результат збережеться автоматично.")
            snap("s1_lab4")
            home(); tap("03 / Даташити")
            setField(0, "http://127.0.0.1:8000")
            for(part in listOf("BZX84C2V4LT1G", "BZX84C2V7LT1G", "BZX84C2V7LT1G")) {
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
