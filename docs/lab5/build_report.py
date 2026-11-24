"""Student report using the established lab4 Word styles and actual lab5 images."""
from pathlib import Path
from docx import Document
from docx.shared import Cm,Pt
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml.ns import qn

ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'course/lab5'
doc=Document(ROOT/'course/lab4/lab4_Chyzhevskyi.docx')
for child in list(doc.element.body):
    if child.tag != qn('w:sectPr'):doc.element.body.remove(child)
C=WD_ALIGN_PARAGRAPH.CENTER
def p(text='',align=None,bold=False,size=14):
    par=doc.add_paragraph()
    if align is not None:par.alignment=align;par.paragraph_format.first_line_indent=Cm(0)
    run=par.add_run(text);run.bold=bold;run.font.size=Pt(size)
    return par
def h(text,new=False):
    par=doc.add_heading(text,level=1)
    if new:par.paragraph_format.page_break_before=True
    return par
def table(rows):
    t=doc.add_table(rows=0,cols=2);t.style='Table Grid'
    for left,right in rows:
        cells=t.add_row().cells
        for cell,text in zip(cells,(left,right)):
            cell.text=text
            for par in cell.paragraphs:
                par.paragraph_format.first_line_indent=Cm(0);par.paragraph_format.line_spacing=1.1
                for run in par.runs:run.font.size=Pt(12)
    return t
p('Міністерство освіти і науки України',C)
p('Національний університет «Львівська політехніка»',C)
par=p('',C);par.paragraph_format.space_before=Pt(14);par.add_run().add_picture(str(OUT/'logo.png'),height=Cm(7))
p('Звіт до лабораторної роботи №5',C,True)
p('з дисципліни',C);p('«Програмування мобільних додатків»',C);p('на тему',C)
p('«Оптимізація архітектури Mobile та FastAPI»',C)
p('Варіант А — Mobile Architecture',C)
par=p('Виконав:\nстудент групи АП-41\nЧижевський М. М.\n\nПрийняв:\nдоц. каф. ІКТ, докт. ф.\nАндрущак В. С.',WD_ALIGN_PARAGRAPH.RIGHT)
par.paragraph_format.space_before=Pt(10)
p('Львів 2026',C)
h('Мета роботи',True)
p('Розділити відповідальність у готовому сценарії Ohmlette та перевірити його без реального backend.')
h('Аналіз коду')
p('Я обрав перевірку доступності backend — кнопку з лабораторної №3. До змін повторив успіх на порту 8000, помилку на 8001 і повернення до робочої адреси. Початковий код зберіг у snapshot та Git.')
p('У DatasheetScreen.kt знайшов три проблеми: обробник кнопки сам створював BackendHealthClient, розбирав JSONObject і керував станом та повідомленнями про помилки. Наприклад, виклик JSONObject(BackendHealthClient().check(address)) напряму зв’язував UI з мережею. Фрагменти й план записав у docs/lab5/SPEC.md.')
h('Виконані зміни')
p('Спочатку додав domain-модель, HealthRepository і дві реалізації: RealHealthRepository та FakeHealthRepository. Потім переніс перевірку адреси в CheckHealth, а стан — у ViewModel і HealthController. Екран показує Idle, Loading, Success або Error. HTTP та JSON залишилися в data-адаптерах.')
p('Залежності передаються через конструктори. HealthComposition створює ViewModel і вибирає repository. Для тесту можна передати fake, не змінюючи екран. Технічні винятки перетворюються на категорії: мережа, тайм-аут, HTTP, некоректна відповідь, введення або невідома помилка.')
p('Після рефакторингу додав кнопку «Повторити перевірку». Вона повторює невдалий запит із тією самою адресою. Зміна адреси скидає попередній стан. Розширення перевірив окремими тестами.')
h('Оновлена архітектура сценарію',True)
p('До змін: DatasheetScreen → HTTP-клієнт → JSON → повідомлення на тому самому екрані.')
p('Після змін код перевірки поділений так:')
par=p('datasheets/health/\n├─ domain/ — моделі, інтерфейс, CheckHealth\n├─ data/ — DTO, mapper, real і fake\n├─ presentation/ — екран, ViewModel, стани\n└─ HealthComposition.kt — створення залежностей')
par.paragraph_format.first_line_indent=Cm(0);par.paragraph_format.line_spacing=1.2
for run in par.runs:run.font.name='Courier New';run.font.size=Pt(12)
p('Потік: HealthPanel → HealthViewModel → HealthController → CheckHealth → HealthRepository. Real-реалізація викликає GET /health; fake повертає заданий результат без мережі.')
table([('Компонент','Відповідальність'),('HealthPanel','Кнопки, завантаження та повідомлення'),('ViewModel і Controller','Стан, повтор, відкидання застарілої відповіді'),('CheckHealth','Перевірка адреси й виклик інтерфейсу'),('Repository та mapper','HTTP/JSON → domain result'),('HealthComposition','Ручний DI та виконавці фонової роботи')])
p('Повний опис до/після збережено у docs/lab5/ARCHITECTURE.md. POST-картку, backend, AI-модель і схему SQLite не змінював. Повної Clean Architecture всього застосунку тут немає.')
h('Перевірка',True)
p('Пройшли 29 JVM-тестів. Нові 18 працюють без HTTP: перевіряють mapper, помилки, введення, стани та retry. Ще 6 Android-перевірок охопили справжній JSON і ViewModel з fake через Factory. Регресійні тести SQLite також пройшли.')
p('На емуляторі перевірив успіх, помилку, повтор і відновлення з’єднання. Після цього створив картку BZX84C2V4LT1G: отримав тип «Діод» і доказ зі сторінки 3; запис з’явився в історії.')
h('Висновок')
p('Я відокремив перевірку backend від екрана й додав повтор запиту. Тепер логіку можна перевірити без сервера. HTTP-запит ще не скасовується фізично; запізнілий результат відкидається. Інші сценарії поки мають стару структуру.')
number=1
for title,items in [('Успіх і контрольована помилка',[('s1_lab5','Backend доступний'),('s2_lab5','Помилка та кнопка повтору')]),('Попередній сценарій після змін',[('s3_lab5','Картка зі сторінкою PDF'),('s4_lab5','Картка збережена в історії')])]:
    h(title,True)
    t=doc.add_table(rows=1,cols=2);t.autofit=False
    for cell,(name,label) in zip(t.rows[0].cells,items):
        cell.width=Cm(8.3)
        par=cell.paragraphs[0];par.paragraph_format.first_line_indent=Cm(0);par.alignment=C
        par.add_run().add_picture(str(OUT/'images'/f'{name}.png'),width=Cm(7.5))
        par=cell.add_paragraph(f'Рисунок {number} — {label}');par.alignment=C
        par.paragraph_format.first_line_indent=Cm(0);par.paragraph_format.line_spacing=1.2
        for run in par.runs:run.font.size=Pt(12);run.italic=True
        number+=1
doc.core_properties.title='Лабораторна робота №5 — Ohmlette'
doc.core_properties.author='Чижевський М. М.'
doc.save(OUT/'lab5_Chyzhevskyi.docx')
print('Lab5 DOCX saved')

# The existing LaTeX project uses the same prose and architecture table.
from docx.text.paragraph import Paragraph
from docx.table import Table
def esc(text):
    return ''.join({'\\':r'\textbackslash{}','&':r'\&','%':r'\%','$':r'\$','#':r'\#','_':r'\_','{':r'\{','}':r'\}'}.get(c,c) for c in text)
old=(ROOT/'course/lab4/main.tex').read_text(encoding='utf-8')
header=old.split(r'\section*{Мета роботи}')[0].replace('роботи №4','роботи №5').replace('«Локальні дані мобільного застосунку»','«Оптимізація архітектури Mobile та FastAPI»\n\nВаріант А — Mobile Architecture')
body=[];started=False
for element in doc.element.body:
    if element.tag==qn('w:p'):
        par=Paragraph(element,doc)
        if par.text=='Мета роботи':started=True
        if par.text=='Успіх і контрольована помилка':break
        if not started:continue
        if par.style.name.startswith('Heading'):
            if par.paragraph_format.page_break_before:body.append(r'\clearpage')
            body.append(r'\section*{'+esc(par.text)+'}')
        elif '\n' in par.text:
            body.append(r'\begin{quote}\small\ttfamily '+esc(par.text).replace('\n',r'\\'+'\n')+r'\end{quote}')
        elif par.text:body += [esc(par.text),'']
    elif element.tag==qn('w:tbl') and started:
        t=Table(element,doc)
        body.append(r'\begin{center}\small\renewcommand{\arraystretch}{1.2}\begin{tabularx}{\textwidth}{|p{4.3cm}|X|}\hline')
        body += [esc(row.cells[0].text)+' & '+esc(row.cells[1].text)+r'\\\hline' for row in t.rows]
        body.append(r'\end{tabularx}\end{center}')
header=header.replace('float,caption,titlesec,array,tabularx','float,caption,titlesec,array,tabularx')
for title,items in [('Успіх і контрольована помилка',[('s1_lab5.png','Backend доступний'),('s2_lab5.png','Помилка та кнопка повтору')]),('Попередній сценарій після змін',[('s3_lab5.png','Картка зі сторінкою PDF'),('s4_lab5.png','Картка збережена в історії')])]:
    body += [r'\clearpage\section*{'+title+'}',r'\begin{figure}[H]\centering',r'\shot{'+items[0][0]+'}{'+items[0][1]+r'}\hfill',r'\shot{'+items[1][0]+'}{'+items[1][1]+'}',r'\end{figure}']
(OUT/'main.tex').write_text(header+'\n'.join(body)+'\n'+r'\end{document}'+'\n',encoding='utf-8')
