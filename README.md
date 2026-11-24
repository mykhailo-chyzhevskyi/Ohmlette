# Ohmlette

Лабораторна №5: **варіант А — Mobile Architecture**, сценарій **GET /health**. Ручний DI, domain model, API mapper, real/fake repository, Idle/Loading/Success/Error і контрольне розширення retry. [Докази й план](docs/lab5/SPEC.md), [архітектура до/після](docs/lab5/ARCHITECTURE.md). Backend залишається ThreadingHTTPServer, перехід на FastAPI не виконувався.

[Звіт №5 DOCX](course/lab5/lab5_Chyzhevskyi.docx), [PDF](course/lab5/lab5_Chyzhevskyi.pdf), [LaTeX](course/lab5/main.tex), [фактичні перевірки](docs/lab5/VALIDATION.md), [питання до захисту](docs/lab5/DEFENSE.md).

Тести без зовнішніх залежностей: `gradlew.bat :app:testDebugUnitTest --tests "*.HealthDomainTest" --tests "*.HealthControllerTest" --offline`. Вони використовують fake та керовані executor, без HTTP і API key. Повна регресія: `gradlew.bat :app:assembleDebug :app:testDebugUnitTest`. Запуск і backend — нижче та у KB. Заміна repository виконується тільки через `HealthComposition.factory(...)`.

Актуальний опис реалізації, API, AI та запуску: [Knowledge Base](docs/kb/README.md). Цільова архітектура й майбутні функції описані окремо; їх не слід вважати вже реалізованими.

Матеріали курсу: [звіт №1](course/lab1/main.tex), [звіт №2](course/lab2/main.tex), [план робіт](course/DEVELOPMENT_PLAN.md), [чекліст функцій](course/FEATURE_CHECKLIST.md). Backend та сценарій №2 описані в [backend/README.md](backend/README.md).

Наступні роботи: [№3](course/lab3/main.tex), [№4 DOCX](course/lab4/lab4_Chyzhevskyi.docx), [№4 LaTeX](course/lab4/main.tex). [Самоперевірка 1–3](docs/review/COURSE_AUDIT.md), [фактичні результати №4](docs/lab4/VALIDATION.md), [підготовка до захисту](docs/lab4/DEFENSE.md).

Офлайн-інструменти електронного інженера для Android. Початкова версія: перерахунок інженерних префіксів і підбір найближчих номіналів E12/E24/E96.

## Запуск

Відкрийте цю папку в Android Studio та дочекайтеся Gradle Sync. Оберіть емулятор або смартфон з Android 8.0 чи новішим і натисніть Run.

Проєкт використовує AGP 9.2.1, Gradle 9.4.1, Kotlin/Compose compiler 2.3.10, compileSdk/targetSdk 37, minSdk 26. Потрібні SDK Platform 37 та Build Tools 36.0.0. JDK — вбудований у Android Studio.

Збирання: `gradlew.bat :app:assembleDebug :app:testDebugUnitTest` на Windows, `./gradlew` на інших системах. Локальний шлях SDK задається у local.properties і не додається до Git.

## Структура

- `Engineering.kt` — незалежні від Android розрахунки та таблиці номіналів.
- `MainActivity.kt` — головний екран і два інструменти Compose. Стан введення зберігається при повороті екрана.
- `EngineeringTest.kt` — перевірки префіксів, меж декад, номіналів і некоректного введення.

У №4 додано автоматичну локальну історію карток даташитів: SQLite, новіші результати зверху, деталі без backend, видалення з підтвердженням. Повторний успішний запит додає окремий запис. AI-дані залишаються неперевіреними; PDF на телефон не зберігається. [Специфікація](docs/lab4/SPEC.md), [рішення](docs/kb/DECISIONS.md), [обмеження](docs/kb/KNOWN_LIMITATIONS.md).

Арифметичний парсер, резисторні мережі, допуски й RC-фільтри ще не реалізовані. Список майбутніх модулів — [course/FEATURE_CHECKLIST.md](course/FEATURE_CHECKLIST.md). Версія для ПК запланована пізніше.

## Перевірка першої версії

Перший етап мав шість JVM-тестів; після №3 їх 11. Сценарій даташита й health перевірялися на емуляторі в №2–3. Нові результати перевірок №4 зберігаються окремо в docs/lab4/. Запуск на фізичному Pixel 8 не слід вважати перевіреним за результатом емулятора.

На Windows JVM-тести можуть не знаходити класи, якщо шлях проєкту або кешу містить кирилицю. Для такого випадку можна задати `GRADLE_USER_HOME` і `OHMLETTE_BUILD_DIR` як абсолютні шляхи без кирилиці та запускати тести з `--no-daemon -Pkotlin.compiler.execution.strategy=in-process`. `OHMLETTE_BUILD_DIR` змінює каталог результатів модуля app, а не вихідний код.
