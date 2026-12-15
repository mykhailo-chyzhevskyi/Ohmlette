package ua.chyzhevskyi.ohmlette.history

import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.view.MotionEvent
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
        if(!clicked) {
            // Some Compose tab labels expose no clickable ancestor to accessibility.
            // Use the current observed label bounds for a real Android touch.
            val bounds=Rect()
            find(text)?.getBoundsInScreen(bounds)
            check(!bounds.isEmpty) { "Cannot locate $text" }
            val time=SystemClock.uptimeMillis()
            for(action in listOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP)) {
                val event=MotionEvent.obtain(time,SystemClock.uptimeMillis(),action,bounds.exactCenterX(),bounds.exactCenterY(),0)
                event.source=android.view.InputDevice.SOURCE_TOUCHSCREEN
                try {check(automation.injectInputEvent(event,true))} finally {event.recycle()}
            }
            clicked=true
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
        SystemClock.sleep(400)
        fields=nodes().filter {it.isEditable}
        fields[index].performAction(AccessibilityNodeInfo.ACTION_FOCUS)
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
        if(mode == "ui-tools") {
            await("Робочий стіл");snap("product_home")
            val cases=listOf(
                Triple("З’єднання конденсаторів","Паралельно, Ф","caps"),
                Triple("Заряд і розряд RC","Стала часу τ, с","rc"),
                Triple("Реактивний опір","Xc, Ом","reactance"),
                Triple("Енергія C та L","Конденсатор, Дж","energy"),
                Triple("Частота, період і фаза","Період із частоти, с","period"))
            for((title,result,name) in cases) {
                setField(0,title);tap(title);await(result);snap("product_"+name)
                tap("Назад");await("Робочий стіл")
            }
            setField(0,"нічогонема");await("Нічого не знайдено. Спробуйте іншу назву.")
            setField(0,"");tap("Картки");await("Пошук за артикулом");snap("product_cards")
            tap("Даташити");await("Точний артикул");snap("product_datasheet")
            tap("Інструменти");await("Робочий стіл")
            return "PASS five calculator screens, search and empty state, cards and datasheet navigation"
        }
        if(mode == "ui-dump") return nodes().joinToString("\n") { "${it.className}: ${it.text}" }
        if(mode == "ui-review" || mode == "ui-review-restart") {
            tap("Картки");await("Мої картки");setField(0,"C2V4");tap("BZX84C2V4LT1G")
            if(mode == "ui-review") {
                await("Я перевірив картку");snap("review_before")
                tap("Я перевірив картку");await("Картку перевірено?");tap("Ще ні");await("Я перевірив картку")
                tap("Я перевірив картку");tap("Так, я перевірив");await("Скасувати позначку перевірки");snap("review_after")
                tap("Картки");tap("Перевірені");await("BZX84C2V4LT1G")
                setField(0,"NO-SUCH-PART");await("Карток за цими умовами немає. Змініть пошук або фільтр.")
                return "PASS review UI: confirm/cancel, reviewed filter and search; ready for force-stop"
            }
            await("Скасувати позначку перевірки");snap("review_restart")
            tap("Скасувати позначку перевірки");await("Я перевірив картку")
            tap("Картки");tap("Перевірені");await("Карток за цими умовами немає. Змініть пошук або фільтр.")
            tap("Усі");setField(0,"");snap("cards_navigation")
            return "PASS review restart: persisted manual review, undo and filter update"
        }
        if(mode == "ui-new-card") {
            tap("Даташити");await("Створити картку");tap("Підключення до сервера")
            setField(0,"http://127.0.0.1:8000");setField(1,"BZX84C2V7LT1G")
            tap("Перевірити backend");await("Backend доступний · multinomial-naive-bayes-v1");tap("Готово")
            tap("Створити картку");await("Картку збережено",90000);snap("new_datasheet")
            tap("Відкрити картку");await("Я перевірив картку");await("BZX84C2V7LT1G");snap("new_card_details")
            tap("Інструменти");tap("Інженерні одиниці");await("Значення");tap("Назад")
            tap("Номінали резисторів");await("Найближчий номінал");tap("Назад");snap("tools_navigation")
            return "PASS new navigation: health, POST, open saved card unreviewed, calculators and back"
        }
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
