"""Build the student DOCX from the verified lab4 text and actual screenshots."""
from pathlib import Path
from docx import Document
from docx.shared import Cm, Pt
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'course' / 'lab4'

def build():
    doc = Document()
    sec = doc.sections[0]
    sec.page_width, sec.page_height = Cm(21), Cm(29.7)
    sec.top_margin = sec.bottom_margin = Cm(2)
    sec.left_margin, sec.right_margin = Cm(2.5), Cm(1.5)
    style = doc.styles['Normal']
    style.font.name, style.font.size = 'Times New Roman', Pt(14)
    style.element.rPr.rFonts.set(qn('w:eastAsia'), 'Times New Roman')
    style.paragraph_format.line_spacing = 1.5
    style.paragraph_format.space_after = Pt(0)
    style.paragraph_format.first_line_indent = Cm(1.25)
    for name in ['Heading 1', 'Heading 2']:
        s = doc.styles[name]; s.font.name='Times New Roman'; s.font.size=Pt(14)
        s.font.color.rgb = None; s.font.bold=True
        for key in ['ascii','hAnsi','eastAsia','cs']: s.element.rPr.rFonts.set(qn('w:'+key),'Times New Roman')
        for key in ['asciiTheme','hAnsiTheme','eastAsiaTheme','cstheme']: s.element.rPr.rFonts.attrib.pop(qn('w:'+key),None)
        s.paragraph_format.alignment=WD_ALIGN_PARAGRAPH.CENTER
        s.paragraph_format.first_line_indent=Cm(0)
        s.paragraph_format.space_before=Pt(8); s.paragraph_format.space_after=Pt(4)
    def p(text='', align=None, bold=False, size=14):
        par=doc.add_paragraph()
        if align is not None:
            par.alignment=align; par.paragraph_format.first_line_indent=Cm(0)
        r=par.add_run(text); r.bold=bold; r.font.size=Pt(size)
        return par
    center=WD_ALIGN_PARAGRAPH.CENTER
    p('Міністерство освіти і науки України',center)
    p('Національний університет «Львівська політехніка»',center)
    par=p('',center); par.paragraph_format.space_before=Pt(14)
    par.add_run().add_picture(str(OUT/'logo.png'),height=Cm(7))
    p('Звіт до лабораторної роботи №4',center,True)
    p('з дисципліни',center)
    p('«Програмування мобільних додатків»',center)
    p('на тему',center)
    p('«Локальні дані мобільного застосунку»',center)
    par=p('Виконав:\nстудент групи АП-41\nЧижевський М. М.\n\nПрийняв:\nдоц. каф. ІКТ, докт. ф.\nАндрущак В. С.',WD_ALIGN_PARAGRAPH.RIGHT)
    par.paragraph_format.space_before=Pt(18)
    p('Львів 2026',center)
    doc.add_page_break()
    def heading(t): doc.add_heading(t,level=1)
    heading('Мета роботи')
    p('Додати до Ohmlette локальну історію запитів і перевірити її після перезапуску застосунку.')
    heading('Хід роботи')
    p('Я описав вимоги в docs/lab4/SPEC.md і вибрав SQLiteOpenHelper для однієї таблиці. SQL виніс у HistoryDao, роботу із записами — у HistoryRepository, стан екрана — у HistoryViewModel. База працює у фоновому потоці.')
    p('Після перевірки відповіді програма додає запис: UUID, дату, артикул, опис джерела, результат і статус «готово». Повтор створює окремий запис. Помилки та неповні відповіді не зберігаються.')
    p('В історії нові записи показуються зверху. Деталі містять власні вхідні дані та результат. Видалення потрібно підтвердити. Текст доступний офлайн; PDF-байти, URI файла й технічні помилки не зберігаються. Із URL прибираються токени. AI-дані залишаються неперевіреними.')
    heading('Перевірка')
    p('На емуляторі Medium Phone API 37.0 я створив картки BZX84C2V4LT1G і BZX84C2V7LT1G з даташита onsemi та повторив другий запит. Потім закрив процес через force-stop і знову відкрив застосунок.')
    table=doc.add_table(rows=1,cols=2); table.style='Table Grid'
    table.rows[0].cells[0].text='Перевірка'; table.rows[0].cells[1].text='Очікуваний і отриманий результат'
    for a,b in [('Повтор запиту','Додано третій запис'),('Force-stop і запуск','Усі три записи збережені'),('Скасування видалення','Запис залишився'),('Видалення і перезапуск','Залишилися два записи'),('Недоступний backend','Помилка; кількість не змінилася')]:
        row=table.add_row();row.cells[0].text=a;row.cells[1].text=b
    for row in table.rows:
        for cell in row.cells:
            for par in cell.paragraphs:
                par.paragraph_format.first_line_indent=Cm(0);par.paragraph_format.line_spacing=1
                for run in par.runs:run.font.size=Pt(12)
    p('APK зібрався. Пройшли 11 JVM-тестів, 10 Android-тестів історії, 4 тести backend і HTTP-перевірка з реальним PDF. Backend та AI не змінював.')
    heading('Висновок')
    p('Я додав постійне зберігання карток, їх перегляд і видалення. Після перезапуску дані залишилися, а сценарій створення картки та перевірка backend продовжили працювати.')
    pairs=[('Історія результатів',[('s1_lab4','Порожня історія'),('s2_lab4','Два різні запити та повтор')]),('Дані після перезапуску',[('s3_lab4','Деталі власного запису'),('s4_lab4','Історія після force-stop')]),('Видалення та помилка',[('s5_lab4','Підтвердження видалення'),('s7_lab4','Недоступний backend')])]
    number=1
    for title,figs in pairs:
        h=doc.add_heading(title,level=1)
        h.paragraph_format.page_break_before=True
        t=doc.add_table(rows=1,cols=2);t.autofit=False
        for cell,(name,caption) in zip(t.rows[0].cells,figs):
            cell.width=Cm(8.3)
            par=cell.paragraphs[0];par.paragraph_format.first_line_indent=Cm(0);par.alignment=center
            par.add_run().add_picture(str(OUT/'images'/f'{name}.png'),width=Cm(7.5))
            par=cell.add_paragraph(f'Рисунок {number} — {caption}');par.alignment=center
            par.paragraph_format.first_line_indent=Cm(0);par.paragraph_format.line_spacing=1.2
            for run in par.runs:run.italic=True;run.font.size=Pt(12)
            number+=1
    doc.core_properties.author='Чижевський М. М.'
    doc.core_properties.title='Лабораторна робота №4 — Ohmlette'
    dest=OUT/'lab4_Chyzhevskyi.docx';doc.save(dest);print(dest)

if __name__=='__main__':build()
