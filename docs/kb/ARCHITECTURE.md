# Реальна структура MVP

```text
Ohmlette/
├── app/src/main/java/ua/chyzhevskyi/ohmlette/
│   ├── MainActivity.kt
│   ├── Engineering.kt
│   ├── history/                  DAO, Repository, ViewModel, Screen, Validator
│   └── datasheets/
│       ├── DatasheetScreen.kt
│       └── BackendHealthClient.kt
├── app/src/main/AndroidManifest.xml
├── app/src/debug/AndroidManifest.xml
├── app/src/test/java/ua/chyzhevskyi/ohmlette/EngineeringTest.kt
├── backend/
│   ├── server.py
│   ├── classifier.py
│   ├── requirements.txt
│   ├── test_backend.py
│   └── check_sample.py
└── calculations/               поки тільки папки з README
```

## Android

[MainActivity.kt](../../app/src/main/java/ua/chyzhevskyi/ohmlette/MainActivity.kt) запускає Compose й отримує HistoryViewModel через ViewModelProvider. `Ohmlette(history)` перемикає екрани рядком home/units/resistors/datasheets/history. Екрани одиниць і номіналів та спільні компоненти залишаються в цьому ж файлі.

[Engineering.kt](../../app/src/main/java/ua/chyzhevskyi/ohmlette/Engineering.kt) — об'єкт без Android-залежностей: parse, convert, format, nearest та таблиці номіналів. Номінали шукаються в сусідніх декадах, повертаються три найближчі за абсолютною різницею опору.

[DatasheetScreen.kt](../../app/src/main/java/ua/chyzhevskyi/ohmlette/datasheets/DatasheetScreen.kt) містить і UI, і HTTP-клієнт `createCard()`. Це ще не завершена MVVM-архітектура всього застосунку. Окремий ViewModel є для історії; репозиторію API, DI-контейнера чи бібліотеки навігації немає.

У №3 додано BackendHealthClient: незалежний від Android UI HTTP GET /health. JSON status=ok перевіряється на екрані; показуються стани перевірки, успіху та помилки. При зміні адреси старий статус очищається. Health і створення картки взаємно блокуються на активному екрані та використовують наявний executor. Тайм-аут мережі не включає очікування у черзі executor. Вихід з екрана не скасовує вже запущений запит.

Запит виконується через HttpURLConnection у single-thread executor. Результат передається в UI через Handler головного потоку. Тайм-аут підключення — 10 с, читання — 90 с. Запит не скасовується при закритті екрана; прапорець alive лише не дозволяє оновити закритий UI.

Адреса, артикул і URL використовують rememberSaveable. Файл, busy, error та card — remember, тому не мають гарантованого відновлення при пересозданні екрана. Адреса додатково записується в SharedPreferences при відправленні. У №4 ручне збереження JSON замінено автоматичним додаванням до SQLite після валідації відповіді. Старі файли `filesDir/cards/` не імпортуються.

## Локальна історія (№4)

`createCard → CardValidator → HistoryViewModel.recordSuccess → HistoryRepository → HistoryDao → SQLite` виконується в мережевому worker. Лише після успішного запису UI повідомляє про збереження. Некоректний JSON або мережева помилка не створюють запису.

Для читання й видалення: `HistoryScreen → HistoryViewModel → worker → HistoryRepository → HistoryDao`; Handler повертає стан до UI. База `databases/ohmlette-history.db` приватна для застосунку. Таблиця history має UUID, час, артикул, очищений опис джерела, стислий і повний результат, статус ready; sequence вирішує порядок за однакового часу. Кожен повторний успішний запит додає новий рядок.

Список і деталі не потребують backend. Позначка «готово» описує завершений запит; AI залишається неперевіреним. Видалення одного рядка потребує підтвердження. PDF-байти, URI файла та технічні помилки не входять до історії. Schema version=1, зміни потребують явної міграції.

HTTP дозволено в debug manifest. Release-версія не має цього винятку для незашифрованого HTTP. INTERNET permission є в основному manifest.

## Потік даташита

```text
DatasheetScreen
  → createCard(): артикул + URL або PDF у base64
  → POST /v1/cards
  → server.py: валідація, завантаження, pypdf
  → classifier.py: класифікація першої сторінки
  → server.py: пошук артикулу по сторінках, збереження PDF
  → JSON-картка
  → Compose: тип, оригінальні фрагменти, сторінки, обмеження
```

Посилання «Відкрити PDF» створює зовнішній ACTION_VIEW на адресу документа з `#page=N`. Перехід на конкретну сторінку залежить від програми перегляду. Картка не включає PDF-байти.

## Backend і зберігання

[server.py](../../backend/server.py) використовує ThreadingHTTPServer зі стандартної бібліотеки. Це не FastAPI/Flask. PdfReader читає текст, а Classifier визначає категорію. PDF зберігається на ПК у `backend/storage/{sha256}.pdf`. Бази даних та облікових записів немає.

Core/calculations і групи calculations ще не підключені як Gradle-модулі. Не вважати правила майбутніх залежностей уже забезпеченими збирачем.
