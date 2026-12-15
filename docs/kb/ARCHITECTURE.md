# Реальна структура MVP

## Поетапне завершення UI

Стан і критерії приймання ведуться у `docs/ui/DELIVERY_PLAN.md`. `CatalogPreferences` зберігає favorites і 4 MRU tool IDs у відокремлених SharedPreferences `tool_catalog`; дані карток не змінюються. `SignalParameterEditor` відкриває точний ввід і повзунки зі значень біля осцилографа. `CircuitValueEditor` редагує той самий стан, що й розрахунок/схема; вибір R/C/L на схемі фільтра або компонента мережі відкриває його редактор. Початковий вертикальний масштаб нового осцилографа — 1 В/под; Auto доступний окремо. В EngInput вибір префікса зберігає фізичне значення в числовому й формульному режимах; числовий режим використовує Decimal IME. Ці зміни потребують окремого GUI-прогону після відновлення авторизації емулятора.

## Офлайн-інструменти, 12.12.2026

`calculations/signals/ScopeMath.kt` обчислює незалежні часові канали для осцилограм. `tools/AnimatedScope.kt` показує їх у Canvas: кешує 601 точку на канал при зміні вводу/масштабу, а на кадрах змінює лише курсор розгортки. Цикл обмежений приблизно 30 кадрами/с, зупиняється на паузі, поза екраном і поза RESUMED lifecycle. `ToolScope` підключений до частоти/фази, RMS, PWM і RC; FilterScreen використовує ту саму панель для вхідного та вихідного синуса. Числова логіка калькуляторів зберігається окремо від анімації.

Іконки каталогу малює `ToolGlyph.kt` у спільній векторній сітці 40×40. Кожен інструмент ToolCatalog має власний glyph ID: не слід повторно призначати загальну антену всім RF-екранам або одну синусоїду різним сигнальним розрахункам. Компонентні позначення R/C/L залишаються доступними для полів величин; піктограми інструментів відрізняються за функцією (резонанс, PWM, NTC-таблиця, AWG, ширина доріжки тощо).

`MainActivity` відповідає за навігацію, пошук і фільтрацію груп. `tools/WorkbenchScreen.kt` маршрутизує інструменти; `ToolCatalog.kt` задає режими й поля простих форм. Математика лежить в `app/src/main/java/ua/chyzhevskyi/ohmlette/calculations/{core,components,signals,sensors,pcb,rf}` без Android-залежностей. `Engineering.parse` використовує інженерну обгортку Keval, не виконує скриптів. JAR staging task копіює залежність у build/vendor для JVM-worker на Windows із кириличним checkout.

Окремі екрани: калькулятор з історією, змішані R/C-мережі з інтерактивною схемою, маркування, RC/RL-фільтри з графіками, імпорт NTC та ручна геометрія падів. `FormToolScreen` обслуговує решту числових інструментів. Мережі, історія калькулятора й імпортована NTC-таблиця зберігаються в окремих SharedPreferences, не в історії AI-карток. Читання й парсинг NTC-таблиці винесені поза UI-потік. Генератор ручних падів повторно використовує FootprintPanel і перевірки/експорт наявного footprint-модуля.

Верхня `calculations/` залишається папками плану, не незалежним Gradle-модулем. Наведений нижче початковий опис MVP не охоплює всі нові файли; для калькуляторів актуальний [перелік](../CALCULATORS.md).

```text
Ohmlette/
├── app/src/main/java/ua/chyzhevskyi/ohmlette/
│   ├── MainActivity.kt
│   ├── Engineering.kt
│   ├── history/                  DAO, Repository, ViewModel, Screen, Validator
│   └── datasheets/
│       ├── DatasheetScreen.kt
│       ├── BackendHealthClient.kt
│       └── health/               domain, data, presentation, composition root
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

[DatasheetScreen.kt](../../app/src/main/java/ua/chyzhevskyi/ohmlette/datasheets/DatasheetScreen.kt) ще містить UI та HTTP-клієнт `createCard()` для POST. Окремі ViewModel є для історії та health. У №5 для GET /health з'явилися repository interface, real/fake реалізації, use case, mapper і ручний DI; цей сценарій описаний [до/після](../lab5/ARCHITECTURE.md). Це не повна Clean Architecture всього застосунку.

BackendHealthClient виконує GET /health. Після №5 його викликає RealHealthRepository; JSON перетворюється на HealthDto, а mapper — на незалежний ServerHealth. HealthPanel → HealthViewModel → HealthController → CheckHealth → HealthRepository. Worker і main delivery створюються у HealthComposition, ViewModel отримує їх ззовні. Стани Idle/Loading/Success/Error; визначені категорії помилок, явний retry останнього невдалого запиту. Зміна адреси очищує статус. Health і POST взаємно блокуються на активному екрані, але тепер мають окремі worker. Тайм-аут не включає очікування черги; вихід з екрана не скасовує HTTP. onCleared відкидає пізній результат і звільняє worker.

Запит виконується через HttpURLConnection у single-thread executor. Результат передається в UI через Handler головного потоку. Тайм-аут підключення — 10 с, читання — 90 с. Запит не скасовується при закритті екрана; прапорець alive лише не дозволяє оновити закритий UI.

Адреса, артикул і URL використовують rememberSaveable. Файл, busy, error та card — remember, тому не мають гарантованого відновлення при пересозданні екрана. Адреса додатково записується в SharedPreferences при відправленні. У №4 ручне збереження JSON замінено автоматичним додаванням до SQLite після валідації відповіді. Старі файли `filesDir/cards/` не імпортуються.

## Локальна історія (№4)

`createCard → CardValidator → HistoryViewModel.recordSuccess → HistoryRepository → HistoryDao → SQLite` виконується в мережевому worker. Лише після успішного запису UI повідомляє про збереження. Некоректний JSON або мережева помилка не створюють запису.

Для читання й видалення: `HistoryScreen → HistoryViewModel → worker → HistoryRepository → HistoryDao`; Handler повертає стан до UI. База `databases/ohmlette-history.db` приватна для застосунку. Таблиця history має UUID, час, артикул, очищений опис джерела, стислий і повний результат, статус ready; sequence вирішує порядок за однакового часу. Кожен повторний успішний запит додає новий рядок.

Список і деталі не потребують backend. Позначка «готово» описує завершений запит. Локальна ручна перевірка користувачем зберігається окремо в reviewed_at; JSON-висновок AI залишається незмінним. Schema version=2: міграція v1→v2 додає nullable reviewed_at через ALTER TABLE, зберігаючи старі записи. Повторний запит створює нову неперевірену картку. Видалення одного рядка потребує підтвердження. PDF-байти, URI файла та технічні помилки не входять до історії.

## Навігація та ручна перевірка

Scaffold у MainActivity надає постійні вкладки «Інструменти», «Даташити», «Картки», заголовок і кнопку назад у деталях/калькуляторах. SaveableStateHolder зберігає ввід для кожного розділу. Кожен розділ має власний scroll state; відкриття картки починається зверху.

Параметри сервера й health згорнуті на екрані даташита. Після успішного POST показується компактний результат і «Відкрити картку»; перехід використовує UUID збереженого запису, не артикул. HistoryScreen дає пошук за артикулом, фільтри перевірки, перегляд фрагментів і відкриття PDF у зовнішній програмі. Для URL використовується очищене джерело, для завантаженого файла — поточний backend і documentId; PDF не є офлайн-копією.

«Я перевірив картку» → підтвердження → ViewModel → Repository → DAO.setReviewed. Дата й позначка переживають перезапуск. Скасування позначки очищує reviewed_at. Користувач підтверджує цілу картку, не окремі числа; структурованих min/typ/max усе ще немає.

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


### Розширення карток, 08.12.2026

backend/gemini.py формує PDF+текст запити та перевіряє параметри; component_templates.py містить групи полів; document_features.py перевіряє відповіді й цитати запитань. server.py координує документ, кеш та HTTP-маршрути. На Android ParameterCards.kt відповідає за параметри і власні виправлення, DocumentQuestions.kt — запитання та локальну останню відповідь, PdfPreviewActivity.kt — PDF, навігацію сторінками й масштабування. Первинний result_json у SQLite залишається незмінним.


### Мобільний інтерфейс, 08.12.2026

`MobileControls.kt` — вибір величин і префіксів у нижній панелі, поля числового значення з окремими одиницями, конвертер зі свапом і номінали. `ToolVisuals.kt` — Canvas-схеми з’єднань та RC, графік RC і двоканальна осцилограма зі зміною часу на поділку. Математичні алгоритми Engineering/QuickMath збережено.

`history/ComponentCover.kt` — огляд картки з кольором/символом типу, статусом перевірки та однією характеристикою із позначкою MIN/TYP/MAX. За наявності власної правки відображає її. Деталі розділено на параметри, запитання й джерела. DatasheetScreen має режими PDF/URL, два кроки вводу та згорнуті налаштування.

Сітка BenchBackground малюється у viewport сторінки зі зміщенням на фактичний scroll offset (1:1). Жовте світіння обмежене плиткою BenchHeading навколо індикатора; глобальної жовтої плями немає.

### Пади, 11.12.2026
FootprintSection.kt — повторний AI-аналіз збереженого PDF, мережеві стани та pad-generated. FootprintPanel.kt — Canvas, вибір, редактор і pad-corrections. AltiumFootprintExport.kt — незалежна від Android перевірка геометрії, генерація DelphiScript та ZIP. backend/footprint_pads.py — prompt, виведення симетричних центрів із розмірів, валідація та один запит виправлення. Сценарій й межі експорту описані в docs/FOOTPRINTS.md.

## Мобільний переглядач, 11.12.2026
Додано FootprintGeometry (bounds і hit-testing у мм), FootprintCanvas (масштаб, переміщення, розміри), PadEditor (нижня панель) та FootprintClient (HTTP поза UI). AI-запити та їх стан тепер належать HistoryViewModel, переживають зміну Activity й вкладки. Експорт має зведення, інструкцію та системне меню поширення. Успішна збірка і 51 JVM-тест; нові тести перевіряють поворот геометрії, порожнє натискання, круг/овал, SOIC8 і QFN32+EP. SOIC/QFN — контрольні геометрії для перевірки експорту, не оцінка витягування AI з реальних даташитів. Подробиці UI-перевірки та меж — docs/FOOTPRINTS.md.
