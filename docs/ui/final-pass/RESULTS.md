# Завершальний прогін13.12.2026

## Пакет стабільності

finishing-check.log: assembleDebug, testDebugUnitTest, lintDebug BUILD SUCCESSFUL;110JVM-тестів,0failures.

- Мережі: перенесення Part/Group у дозволену групу, захист циклів/кореня, rebasing шляхів, undo;9нових тестів.
- Картки: чернетка виправлення переживає recreation/перехід; точні accessibilitylabels PDF/edit/quote/reset.
- Сервер: перевірка endpoint перед обома savepaths;401/403/404 відрізняються від PDF-помилок; нові регресійні тести.
- Осцилограф: кнопка закриття розгорнутого вигляду зверху; відкриття шкал не лишає sheet за Dialog.

## Фактичний200% font GUI

Через Settings→Display size&text встановлено font_scale2.0; read-only adb підтвердив2.0. Каталог і бібліотека прокручуються, дані переносяться; виявлено надто високий labelпошуку та бокове приховування filters. Виправлення: коротке «Знайти картку», FlowRow filters, max2рядки нижніхnavlabels. Скриншоти before: catalog-font200.png/cards-font200-before.png.

Після тесту через UI повернуто початкову позицію fontslider; read-only adb підтвердивfont_scale1.0. display_size/brightness/volume/security не змінювались.

font-fixes.log — окрема фінальна збірка цих layoutправок. Їх повторний200% GUI ще не зарахований. Це не повний прогін усіхекранів,TalkBack,contrastscanner,landscape,Pixel8 чи Altium.
