# Ohmlette

Android-застосунок з інструментами електронного інженера: офлайн-калькулятори, робота з падами та картки PDF-даташитів.

## Можливості

- Калькулятор виразів: `4k7`, `100n`, `1/(2*pi*10k*100n)`, функції та історія.
- Інженерні одиниці, номінали R/C E6–E96, маркування й вкладені послідовні/паралельні мережі з допусками.
- RC/RL-фільтри з графіками, заряд RC, RLC, RMS, PWM, NTC з імпортом таблиці, проводи/PCB та RF-розрахунки.
- Ручні ряди падів, 2D-перегляд, редагування і підготовка Altium-експорту. Повний [перелік калькуляторів та їхніх меж](docs/CALCULATORS.md).
- Картка за артикулом і PDF-файлом або HTTPS-посиланням: тип компонента, текстові фрагменти та сторінки джерела.
- Перевірка доступності backend і повтор невдалої перевірки.
- Автоматична SQLite-історія карток: список, деталі офлайн та видалення з підтвердженням.

Розрахунки та збережені картки працюють офлайн. Для нового AI-аналізу потрібні Python backend, інтернет і Gemini API-ключ у `backend/.env` (див. `.env.example`). PDF та текст передаються Google Gemini. Min/typ/max, умови й абсолютні максимуми показуються окремо; цитати можна відкрити у вбудованому PDF-переглядачі. Після першого відкриття PDF зберігається на телефоні.

Є шаблони діода, резистора, конденсатора й дроселя, кеш аналізу, примусовий повтор, власні виправлення параметрів та запитання до PDF із цитатами. Картка залишається неперевіреною, поки користувач не звірить її з джерелом. Збіг цитати не гарантує правильного прочитання таблиці AI. Режим `OHMLETTE_AI=naive-bayes` залишено як простий класифікатор без числових параметрів.

## Запуск Android

1. Відкрийте кореневу папку `Ohmlette` в Android Studio, дочекайтеся Gradle Sync.
2. Оберіть конфігурацію `app` та емулятор або телефон з Android 8.0+.
3. Натисніть Run.

Стек: Kotlin, Jetpack Compose / Material 3, SQLite. AGP 9.2.1, Gradle 9.4.1, Compose compiler 2.3.10, compileSdk/targetSdk 37, minSdk 26. Потрібні SDK Platform 37 та Build Tools 36.0.0; JDK — вбудований в Android Studio. Шлях SDK задається в локальному `local.properties`.

Збірка й тести з кореня проєкту:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

На macOS/Linux використовуйте `./gradlew`. На Windows, якщо JVM-тести не працюють через кирилицю в шляхах, задайте `GRADLE_USER_HOME` та `OHMLETTE_BUILD_DIR` як абсолютні шляхи без кирилиці й додайте `--no-daemon -Pkotlin.compiler.execution.strategy=in-process`. Деталі — у [документації перевірок](docs/kb/TESTING.md).

## Запуск backend

Потрібен Python 3.11+. Команди з папки `backend`:

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe server.py --host 127.0.0.1 --port 8000
```

Для емулятора вкажіть у розділі «Даташити» адресу `http://10.0.2.2:8000`. Альтернатива через Android SDK Platform-Tools:

```powershell
adb reverse tcp:8000 tcp:8000
```

Після `adb reverse` адреса в застосунку — `http://127.0.0.1:8000`. Це також підходить для підключеного через USB телефона. Сервер має залишатися запущеним. HTTP дозволений у debug-збірці; backend без авторизації призначений для власного ПК та довіреної мережі.

## Структура та розробка

- `app/` — Android-клієнт: інтерфейс, розрахунки, HTTP-адаптери й локальна історія.
- `app/src/main/java/ua/chyzhevskyi/ohmlette/datasheets/health/` — domain, data, presentation і ручний DI; real/fake repository обирається через `HealthComposition.factory(...)`.
- `backend/` — HTTP API на Python, читання PDF, Gemini, перевірка цитат і кеш.
- `app/src/main/java/ua/chyzhevskyi/ohmlette/calculations/` — математика за групами core/components/signals/sensors/pcb/rf без Android-залежностей.
- `app/src/main/java/ua/chyzhevskyi/ohmlette/tools/` — каталог, режими й екрани калькуляторів.
- `calculations/` — початкові папки плану; поки не окремі Gradle-модулі.
- `docs/kb/` — актуальна документація реалізації.

Тести логіки health без HTTP та запущеного backend:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "*.HealthDomainTest" --tests "*.HealthControllerTest" --offline
```

Тести backend із папки `backend`: `.\.venv\Scripts\python.exe -m unittest -v`.

Перед змінами прочитайте [Knowledge Base](docs/kb/README.md) і [правила для агентів](AGENTS.md). Окремі розділи: [архітектура](docs/kb/ARCHITECTURE.md), [API](docs/kb/API.md), [AI-компонент](docs/kb/AI.md), [тестування](docs/kb/TESTING.md), [обмеження](docs/kb/KNOWN_LIMITATIONS.md). Секрети, `local.properties`, віртуальні середовища та результати збірки не додаються до Git.

Математичний парсер: [Keval 2.0.1](https://github.com/notKamui/Keval), MIT; ліцензія й походження артефакту — `third_party/keval/`. JAR входить у репозиторій для офлайн-збірки.
