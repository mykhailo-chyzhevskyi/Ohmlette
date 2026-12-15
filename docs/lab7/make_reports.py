from pathlib import Path
import json, shutil, html
from reportlab.platypus import SimpleDocTemplate,Paragraph,Spacer,PageBreak,Image,Table,TableStyle,KeepTogether
from reportlab.lib.styles import getSampleStyleSheet,ParagraphStyle
from reportlab.lib.enums import TA_CENTER,TA_RIGHT,TA_JUSTIFY
from reportlab.lib import colors
from reportlab.lib.units import cm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont

ROOT=Path(__file__).resolve().parents[2]
pdfmetrics.registerFont(TTFont('TimesUA','C:/Windows/Fonts/times.ttf'))
pdfmetrics.registerFont(TTFont('TimesUABold','C:/Windows/Fonts/timesbd.ttf'))
styles=getSampleStyleSheet()
styles.add(ParagraphStyle('BodyUA',fontName='TimesUA',fontSize=14,leading=21,alignment=TA_JUSTIFY,firstLineIndent=35,spaceAfter=7))
styles.add(ParagraphStyle('HeadUA',fontName='TimesUABold',fontSize=14,leading=19,alignment=TA_CENTER,spaceBefore=14,spaceAfter=9))
styles.add(ParagraphStyle('CenterUA',fontName='TimesUA',fontSize=14,leading=20,alignment=TA_CENTER,spaceAfter=8))
styles.add(ParagraphStyle('RightUA',fontName='TimesUA',fontSize=14,leading=20,alignment=TA_RIGHT,spaceAfter=8))
styles.add(ParagraphStyle('CellUA',fontName='TimesUA',fontSize=10.5,leading=14))

def text(s,style='BodyUA'):return Paragraph(html.escape(s).replace('\n','<br/>'),styles[style])
def esc(s):
    for a,b in [('\\',r'\textbackslash{}'),('&',r'\&'),('%',r'\%'),('_',r'\_'),('#',r'\#')]:s=s.replace(a,b)
    return s
def image(path,height=9*cm):
    from PIL import Image as PImage
    w,h=PImage.open(path).size
    return Image(str(path),width=min(7*cm,height*w/h),height=min(height,7*cm*h/w))

def make(n,title,sections,rows,headers,shot,caption):
    folder=ROOT/'course'/f'lab{n}';folder.mkdir(parents=True,exist_ok=True)
    shutil.copy(ROOT/'course/lab5/logo.png',folder/'logo.png')
    shutil.copy(ROOT/shot,folder/'images'/f's1_lab{n}.png')
    story=[text('Міністерство освіти і науки України','CenterUA'),text('Національний університет «Львівська політехніка»','CenterUA'),Spacer(1,.5*cm),image(folder/'logo.png',7*cm),Spacer(1,.7*cm),text(f'Звіт до лабораторної роботи №{n}','HeadUA'),text('з дисципліни «Програмування мобільних додатків»','CenterUA'),text(title,'CenterUA'),Spacer(1,.8*cm),text('Виконав:\nстудент групи АП-41\nЧижевський М. М.\n\nПрийняв:\nдоц. каф. ІКТ, докт. ф.\nАндрущак В. С.','RightUA'),Spacer(1,.4*cm),text('Львів 2026','CenterUA'),PageBreak()]
    pre=(ROOT/'course/lab5/main.tex').read_text(encoding='utf-8').split(r'\begin{document}')[0]
    tex=pre+r'\begin{document}'+'\n'+r'\begin{titlepage}\begin{center}Міністерство освіти і науки України\par Національний університет «Львівська політехніка»\par\vspace{0.5cm}\includegraphics[height=7cm]{logo.png}\par\vspace{0.7cm}'+f'Звіт до лабораторної роботи №{n}'+r'\par з дисципліни «Програмування мобільних додатків»\par '+esc(title)+r'\end{center}\begin{flushright}Виконав:\\студент групи АП-41\\Чижевський М. М.\\[0.7cm]Прийняв:\\доц. каф. ІКТ, докт. ф.\\Андрущак В. С.\end{flushright}\vfill\begin{center}Львів 2026\end{center}\end{titlepage}'+'\n'
    for heading,paragraph in sections:
        story.extend([text(heading,'HeadUA'),text(paragraph)])
        tex+=r'\section*{'+esc(heading)+'}\n'+esc(paragraph)+'\n\n'
        if heading.startswith('3.'):
            data=[[text(x,'CellUA') for x in headers]]+[[text(str(x),'CellUA') for x in row] for row in rows]
            table=Table(data,colWidths=([2.9*cm,3.6*cm,3.7*cm,3.3*cm] if n==6 else [1.1*cm,6.4*cm,6*cm]),repeatRows=1,hAlign='CENTER')
            table.setStyle(TableStyle([('GRID',(0,0),(-1,-1),.4,colors.grey),('BACKGROUND',(0,0),(-1,0),colors.HexColor('#eeeeee')),('VALIGN',(0,0),(-1,-1),'TOP'),('LEFTPADDING',(0,0),(-1,-1),5),('RIGHTPADDING',(0,0),(-1,-1),5)]))
            story.extend([Spacer(1,8),table,Spacer(1,9)])
            tex+=r'\begin{center}\small\begin{tabularx}{\textwidth}{|'+ '|'.join(['X']*len(headers))+r'|}\hline'+' & '.join(map(esc,headers))+r'\\\hline'+'\n'
            tex+='\n'.join(' & '.join(esc(str(x)) for x in row)+r'\\\hline' for row in rows)+r'\end{tabularx}\end{center}'+'\n'
    story.extend([text('Інтерфейс застосунку','HeadUA'),image(folder/'images'/f's1_lab{n}.png',9*cm),text(caption,'CenterUA')])
    tex+=r'\begin{figure}[H]\centering\includegraphics[height=9cm]{s1_lab'+str(n)+r'.png}\caption{'+esc(caption)+r'}\end{figure}\end{document}'
    (folder/'main.tex').write_text(tex.replace('\\hlineВхід','\\hline Вхід').replace('\\hlineID','\\hline ID'),encoding='utf-8')
    SimpleDocTemplate(str(folder/f'lab{n}_Chyzhevskyi.pdf'),pagesize=(21*cm,29.7*cm),leftMargin=2.5*cm,rightMargin=1.5*cm,topMargin=2*cm,bottomMargin=2*cm,title=f'Ohmlette — лабораторна №{n}',author='Чижевський М. М.').build(story)

def main():
    d=json.loads((ROOT/'docs/lab6/evaluation.json').read_text(encoding='utf-8'))
    rows=[]
    for c in d['cases']:
        r=c['runs'];success=[x for x in r if x['status']=='success']
        rows.append([c['part'] or 'Порожній артикул','Клас «діод»; 0 параметрів' if c['part'] else 'Не подається моделі',('/'.join(str(len(x['result']['parameters'])) for x in success)+' параметрів' if success else 'Без результату; модель не викликалась'),('/'.join(str(x['seconds']) for x in success)+' с' if success else 'Відмова до AI')])
    make(6,'Розвиток AI-функціональності мобільного застосунку',[
        ('Мета роботи','Розширити створення картки даташита: замість визначення лише типу компонента отримувати параметри з умовами, цитатами та сторінками PDF.'),
        ('1. Що було і що я додав','Я обрав варіант А — розвиток наявної AI-функції. Початковий Naive Bayes визначав клас і знаходив текстові фрагменти, але не заповнював числові поля. Щоб карткою можна було користуватися, я додав обробку PDF через Gemini та перевірку отриманих даних. Вихідний стан зафіксовано комітом 57c932b.'),
        ('2. Як працює нова функція','Смартфон передає PDF або посилання й точний артикул на Python backend. Сервер перевіряє документ і наявність артикула, gemini.py викликає модель, а validate перевіряє сторінку, цитату, числа й порядок min/max. Результат повертається в Android і зберігається в SQLite. Підготовка PDF, виклик AI та перевірка відповіді розділені. Для прогону використано gemini-3.1-flash-lite, temperature=0; мережевий таймаут одного виклику — 45 с.'),
        ('3. Перевірка на прикладах','15 грудня я перевірив 10 входів одного сімейства стабілітронів: шість типових, два граничні та два некоректні. Кожен придатний вхід подавався двічі. Критерій: отримати хоча б один числовий параметр із підтвердженою цитатою; неправильний артикул не має спричиняти вигадані параметри. У таблиці наведено кількість полів і час двох відповідей.'),
        ('4. Регресія та обмеження','35 backend-тестів пройшли, Android debug APK зібрано й JVM-тести виконано успішно. Перевірені хибні цитати, неправильні сторінки, min/max, квота та повтор тимчасової помилки. Історичний журнал №4 зберіг два артикули й повторні запити, тому п’ять різних старих входів не приписував: перші п’ять рядків — відновлений регресійний набір. Старий класифікатор і нову обробку запускали на тих самих текстах.'),
        ('Висновок','Я перетворив класифікацію на заповнення картки з джерелами. Наявність цитати перевіряється автоматично, але правильність тлумачення таблиці потрібно звіряти вручну. Набір одного сімейства не доводить точність для всіх компонентів. Реалізацію й тести допомагав готувати coding agent; фактичні відповіді збережено в docs/lab6/evaluation.json.')],rows,['Вхід','До змін','Gemini: два запуски','Час / результат'],'docs/ui/delivery-stage3/compact-card.png','Картка з min/typ/max та умовами; знімок перевірки 13.12.2026')
    checks=[['FT-01','Збірка APK та JVM-тести','PASS: lab67-android.log'],['FT-02','Backend, контракти, цитати, кеш','PASS: 35 unittest, lab67-backend-tests.log'],['FT-03','Реальний AI, 6 типових входів × 2','Відповіді та час: evaluation.json'],['FT-04','Два граничні входи × 2','Відповіді: evaluation.json'],['FT-05','Неіснуючий і порожній артикул','Модель не викликається'],['FT-06','Збережені картки після перезапуску','Пройдено 13.12: DELIVERY_VERIFICATION.md'],['FT-07','Недоступний backend','Помилка видима, форма збережена; stage2'],['FT-08','Повтор запиту та захист дублів','Автотести AnalysisGate; новий live UI не повторено'],['FT-09','Картка та джерела PDF','Пройдено раніше: compact-card.png; новий прогін зупинено'],['FT-10','Шрифт 200% та навігація','Частково: final-pass; виправлення зібрані, повторний GUI потрібен']]
    make(7,'Підсумкова інтеграція, тестування та демонстрація мобільного AI застосунку',[
        ('Мета роботи','Об’єднати основні функції Ohmlette, перевірити створення й збереження картки та підготувати встановлення і демонстрацію застосунку.'),
        ('1. Основний сценарій','Користувач обирає даташит, вводить артикул і запускає аналіз. Застосунок показує картку з параметрами та джерелами; далі можна відкрити PDF, виправити значення або зберегти позначку власної перевірки. Критерії: коректні дані доходять до картки, некоректний вхід не дає вигаданих полів, повтор не дублює активний запит, збережена картка відкривається офлайн.'),
        ('2. Що я інтегрував і виправив','Android відповідає за введення, стани екрана та SQLite; backend — за PDF, кеш і Gemini; перевірка цитат відокремлена від виклику моделі. Щоб завершити сценарій, я додав відновлення чернетки, блокування подвійного запуску, перевірку адреси перед збереженням і зрозумілі мережеві помилки. Щоб не губити правки, стан редактора картки зберігається при перебудові екрана. Платний ключ лишається в backend/.env і не вбудовується в APK.'),
        ('3. Результати перевірок','Автоматичні перевірки виконані 15.12.2026 для коду на базі 57c932b. Мобільні докази нижче взяті з попередніх зафіксованих прогонів Recovery API 37. Нову перевірку через керування ПК було зупинено, тому її не позначено пройденою. Тести з підміною AI перевіряють обробку збоїв, а успішні відповіді Gemini перевірені окремими живими викликами.'),
        ('4. Встановлення та демонстрація','Для запуску потрібні Android 8.0+, Python 3.11+, залежність pypdf і доступ до Gemini. Backend запускається командою python server.py --host 127.0.0.1 --port 8000. Для емулятора використовується 10.0.2.2:8000 або adb reverse і 127.0.0.1:8000. Ключ і модель задаються в локальному .env. APK — навчальна debug-збірка; інструкція запуску є в README.'),
        ('5. План захисту та межі результату','За 7–10 хвилин я покажу задачу й користувача, створення картки з реальним AI, відкриття джерела та історії, недоступний сервер і повтор після його запуску. Потім поясню архітектуру, таблицю прикладів і обмеження. Новий наскрізний мобільний успіх зі збоєм і відновленням ще потрібно повторити перед захистом. Це не замінюється автотестами. Публікація в Google Play та імпорт у справжній Altium тут не перевірялися.'),
        ('Висновок','Я підготував інтегровану збірку й докази автоматичних та живих AI-перевірок. Під час роботи виправив втрату чернеток, перевірку адреси та повідомлення про помилки. Для повного завершення приймання залишив явні відкриті GUI-перевірки, а не записав їх як успішні. Детальні дані й інструкції збережені в репозиторії.')],checks,['ID','Перевірка','Фактично / доказ'],'docs/ui/delivery-stage2/backend-unavailable.png','Контрольований збій backend; знімок попереднього прогону')

if __name__=='__main__':main()
