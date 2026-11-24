# №5 — фактичні перевірки

## Послідовність

- 20525f2 — стан перед №5.
- bab09f0 — докази, план і snapshot без зміни production. Існуючий JVM-набір без змін: 11 тестів (Gradle cached). UI baseline на старому APK: PASS success/error/reset/recovery; оригінальні b1_lab5.png, b2_lab5.png лежать тут.
- 4cb8f81 — domain, DTO mapper, real/fake repository. assembleDebug і testDebugUnitTest: BUILD SUCCESSFUL, 20 JVM-тестів. Старий екран ще використовував транспорт напряму.
- ae4b9a1 — ViewModel, Controller, UI state, manual DI. assembleDebug і testDebugUnitTest: BUILD SUCCESSFUL, 26 JVM-тестів. Новий APK повторив baseline health: PASS. Назва режима ui-lab5-baseline означала повтор тих самих перевірок; це вже був рефакторений APK.
- 4372e2c — retry після рефакторингу, три додаткові unit-тести, Android-перевірки Factory/JSON. assembleDebug, assembleDebugAndroidTest та повний testDebugUnitTest: BUILD SUCCESSFUL, 29 JVM-тестів.
- Окремий прогін лише HealthDomainTest/HealthControllerTest через --offline --tests: BUILD SUCCESSFUL, 18 тестів. Жодних HTTP-запитів у них немає; відключення мережевих адаптерів Windows не виконувалося. Немає API key або зовнішнього AI.

## Фінальний Android

Емулятор Medium Phone API 37.0. Backend на ПК 127.0.0.1:8000, adb reverse. Робочі дані №4 збережено (2 записи); очищення сховища не виконувалося.

`health-data`: PASS 6 checks — справжній JSONObject (valid/status down/malformed/ai wrong type) та ViewModel з fake success/error через справжню HealthComposition Factory. Fake використовував .invalid-адресу без HTTP, тому живий backend йому не потрібний.

`ui-lab5`: перевірено успіх 8000 (s1), контрольовану Network-помилку 8001 (s2), натискання retry зі збереженням адреси, повернення 8000 й успіх. Після цього створено картку BZX84C2V4LT1G, отримано сторінку 3 та повідомлення збереження (s3). Прогін завершився FAIL на тестовому кліку «← Інструменти» після прокручування. Цей вихід не зараховано як повний PASS.

Після виправлення синхронізації кліку `ui-lab5-history` відкрив застосунок у новому процесі: PASS — три записи SQLite, нова картка зверху та її власні деталі (s4). Запит повторно не відправлявся, записи не підмінялися. Скріншоти — course/lab5/images/.

Повторний незалежний прогін 10 SQLite instrumentation-тестів: 10/10 passed, окрема випадкова тестова база. Backend, classifier, API і схема робочої БД не змінені.

## Перевірка меж і документів

Domain та presentation health не імпортують HTTP/JSON/Android Context. Окремий низькорівневий BackendHealthClient зберіг старий шлях як data-адаптер. Real/fake міняються параметром HealthComposition.factory без зміни HealthPanel.

Snapshot генерується tools/build_codebase_md.py з фактичних Kotlin/Gradle/manifest; секрети, PDF, build та local.properties виключені. Snapshot — для локальної перевірки, у Gemini нічого не завантажувалося. Докази AI-аналізу в SPEC.md звірено через пошук реальних фрагментів; неіснуючі проблеми позначені непідтвердженими.

LaTeX перевірений compile_latex_document: success. DOCX експортований штатним Word у PDF; канонічний render_docx.py через Word-PDF adapter створив 6 PNG-сторінок. Усі шість переглянуто: без порожніх сторінок, обрізаних таблиць чи зламаного дерева. Звіт містить архітектуру до/після й чотири справжні скріншоти.

Фізичний Pixel 8, Android file picker та PDF viewer у цьому прогоні не перевірялися. Повної Clean Architecture, фізичного скасування HTTP та FastAPI немає — цього обраний обсяг не вимагав.
