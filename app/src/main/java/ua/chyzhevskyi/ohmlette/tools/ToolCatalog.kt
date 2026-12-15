package ua.chyzhevskyi.ohmlette.tools

import ua.chyzhevskyi.ohmlette.calculations.core.*
import ua.chyzhevskyi.ohmlette.calculations.signals.SignalMath
import ua.chyzhevskyi.ohmlette.calculations.sensors.SensorMath
import ua.chyzhevskyi.ohmlette.calculations.pcb.*
import ua.chyzhevskyi.ohmlette.calculations.rf.RadioMath

data class ToolField(val label:String,val unit:String,val initial:String)
data class ToolMode(val title:String,val fields:List<ToolField>,val calculate:(List<Double>)->Calculation)
data class WorkbenchTool(val id:String,val title:String,val description:String,val group:String,val glyph:String,val modes:List<ToolMode> = emptyList())
private fun field(label:String,unit:String,value:String)=ToolField(label,unit,value)
private fun mode(title:String,vararg fields:ToolField,calculate:(List<Double>)->Calculation)=ToolMode(title,fields.toList(),calculate)
val workbenchTools=listOf(


    WorkbenchTool("reactance","Реактивний опір","Xc, Xl та зворотний підбір L / C","Сигнали","reactance",listOf(
        mode("Конденсатор → Xc",field("Частота","Гц","1k"),field("Ємність","Ф","100n")) {v->positive(v[0],v[1]);Calculation(listOf(Measure("Модуль Xc",1/(2*kotlin.math.PI*v[0]*v[1]),"Ом")),listOf("Zc = −jXc; ідеальний конденсатор без ESR."))},
        mode("Котушка → Xl",field("Частота","Гц","1k"),field("Індуктивність","Гн","10m")) {v->positive(v[0],v[1]);Calculation(listOf(Measure("Xl",2*kotlin.math.PI*v[0]*v[1],"Ом")),listOf("Zl = jXl; ідеальна індуктивність без втрат."))},
        mode("Xc → ємність",field("Частота","Гц","1k"),field("Модуль Xc","Ом","1591.54943")) {v->positive(v[0],v[1]);Calculation(listOf(Measure("Ємність",1/(2*kotlin.math.PI*v[0]*v[1]),"Ф")))},
        mode("Xl → індуктивність",field("Частота","Гц","1k"),field("Реактивний опір","Ом","62.831853")) {v->positive(v[0],v[1]);Calculation(listOf(Measure("Індуктивність",v[1]/(2*kotlin.math.PI*v[0]),"Гн")))},
        mode("Резонанс LC",field("Індуктивність","Гн","10m"),field("Ємність","Ф","100n")) {v->positive(v[0],v[1]);Calculation(listOf(Measure("Частота резонансу",1/(2*kotlin.math.PI*kotlin.math.sqrt(v[0]*v[1])),"Гц")))})),
    WorkbenchTool("energy","Енергія C та L","Лише параметри вибраного компонента","Сигнали","energy",listOf(
        mode("Конденсатор",field("Ємність","Ф","1000u"),field("Напруга","В","12")) {v->positive(v[0]);Calculation(listOf(Measure("Накопичена енергія",v[0]*v[1]*v[1]/2,"Дж")),listOf("E = C·V²/2; ідеальний конденсатор."))},
        mode("Котушка",field("Індуктивність","Гн","10m"),field("Струм","А","2")) {v->positive(v[0]);Calculation(listOf(Measure("Накопичена енергія",v[0]*v[1]*v[1]/2,"Дж")),listOf("E = L·I²/2; стала індуктивність, насичення не враховане."))})),
    WorkbenchTool("period","Частота, період і фаза","Перерахунки в обидва боки","Сигнали","period",listOf(
        mode("Частота → період",field("Частота","Гц","1k")) {v->positive(v[0]);Calculation(listOf(Measure("Період",1/v[0],"с")))},
        mode("Період → частота",field("Період","с","1m")) {v->positive(v[0]);Calculation(listOf(Measure("Частота",1/v[0],"Гц")))},
        mode("Затримка → фаза",field("Частота","Гц","1k"),field("Затримка","с","250u")) {v->positive(v[0]);Calculation(listOf(Measure("Фаза без згортання",360*v[0]*v[1],"°")))},
        mode("Фаза → затримка",field("Частота","Гц","1k"),field("Фаза","°","90")) {v->positive(v[0]);Calculation(listOf(Measure("Затримка",v[1]/(360*v[0]),"с")))})),
    WorkbenchTool("attenuator","Атенюатор π / T","Підбір і ослаблення після E24","RF","attenuator",listOf(true,false).map {pi->mode(if(pi) "π-атенюатор" else "T-атенюатор",field("Ослаблення","dB","10"),field("Опір джерела й навантаження","Ом","50")) {v->RadioMath.attenuator(v[0],v[1],pi)}}),
    WorkbenchTool("link","Бюджет радіолінії","Потужність і запас у вільному просторі","RF","link",listOf(mode("Пряма видимість",field("Потужність передавача","dBm","14"),field("Підсилення TX-антени","dBi","2"),field("Підсилення RX-антени","dBi","2"),field("Інші втрати","dB","2"),field("Чутливість приймача","dBm","-120"),field("Частота","Гц","868M"),field("Відстань","м","1k")) {v->RadioMath.link(v[0],v[1],v[2],v[3],v[4],v[5],v[6])})),
    WorkbenchTool("lora","LoRa Time on Air","Тривалість сирого LoRa-пакета","RF","lora",listOf(false,true).flatMap {crc->listOf(false,true).map {implicit->mode("${if(crc) "CRC" else "Без CRC"} · ${if(implicit) "implicit" else "explicit"}",field("Spreading factor","SF","7"),field("Смуга BW","Гц","125k"),field("Coding rate: 1=4/5, 4=4/8","","1"),field("Розмір даних","байт","20"),field("Преамбула","симв","8")) {v->RadioMath.lora(v[0],v[1],v[2],v[3],v[4],crc,implicit)}}}),
    WorkbenchTool("twin-t","Режекторний twin-T","Підбір номіналів для 50 / 60 Гц","Сигнали","twin-t",listOf(mode("Ідеальна ненавантажена схема",field("Частота режекції","Гц","50"),field("Базова ємність C","Ф","100n")) {v->positive(v[0],v[1]);val r=1/(2*kotlin.math.PI*v[0]*v[1]);Calculation(listOf(Measure("R₁ = R₂",r,"Ом"),Measure("R₃ = R/2",r/2,"Ом"),Measure("C₁ = C₂",v[1],"Ф"),Measure("C₃ = 2C",2*v[1],"Ф")),listOf("Класична збалансована twin-T: резистивна T-гілка R,R,2C та ємнісна T-гілка C,C,R/2. Глибина режекції залежить від узгодження допусків, опору джерела й навантаження."))})),
    WorkbenchTool("calculator","Калькулятор","Вирази, префікси та історія","Загальне","calculator"),
    WorkbenchTool("markings","Маркування компонентів","SMD, EIA-96, кольори та коди C","Компоненти","markings"),
    WorkbenchTool("network","Резисторні мережі","Змішані групи та допуски","Компоненти","network"),
    WorkbenchTool("filters","Пасивні фільтри","RC / RL · підбір R, C, L і АЧХ","Сигнали","filters"),
    WorkbenchTool("ntc-table","Таблиця NTC","Імпорт таблиці виробника","Датчики","ntc-table"),
    WorkbenchTool("manual-pads","Ручний футпрінт","Ряди падів і експорт в Altium","PCB","manual-pads"),
    WorkbenchTool("rc","Заряд і розряд RC","Початкова напруга та час до цілі","Сигнали","rc",listOf(
        mode("Напруга через час",field("Опір R","Ом","10k"),field("Ємність C","Ф","100u"),field("Початкова V₀","В","0"),field("Кінцева V∞","В","5"),field("Час","с","1")) {v->SignalMath.rc(v[0],v[1],v[2],v[3],v[4],false)},
        mode("Час до напруги",field("Опір R","Ом","10k"),field("Ємність C","Ф","100u"),field("Початкова V₀","В","0"),field("Кінцева V∞","В","5"),field("Цільова напруга","В","3.160602794")) {v->SignalMath.rc(v[0],v[1],v[2],v[3],v[4],true)})),
    WorkbenchTool("rlc","Резонанс RLC","Частота, добротність і смуга","Сигнали","rlc",listOf(false,true).map {parallel->mode(if(parallel) "Паралельна RLC" else "Послідовна RLC",field("Опір втрат R","Ом",if(parallel) "10k" else "10"),field("Індуктивність L","Гн","10m"),field("Ємність C","Ф","100n")) {v->SignalMath.rlc(v[0],v[1],v[2],parallel)}}),
    WorkbenchTool("pwm-rc","PWM через RC","Середня напруга та пульсації","Сигнали","pwm-rc",listOf(mode("Усталений режим",field("Опір R","Ом","10k"),field("Ємність C","Ф","1u"),field("Частота PWM","Гц","1k"),field("Заповнення D","%","50"),field("Нижній рівень","В","0"),field("Верхній рівень","В","5")) {v->SignalMath.pwm(v[0],v[1],v[2],v[3],v[4],v[5])})),
    WorkbenchTool("waveform","RMS і амплітуда","Форма сигналу та DC-зміщення","Сигнали","waveform",listOf("Синус","Прямокутник ±A","Трикутник","Імпульси 0…A").mapIndexed {i,label->mode(label,field("Амплітуда A","В","5"),field("DC-зміщення","В","0"),*if(i==3) arrayOf(field("Заповнення","%","25")) else emptyArray()) {v->SignalMath.waveform(v[0],v[1],v.getOrElse(2){50.0},i)}}),
    WorkbenchTool("ntc","NTC-термістор","Температура ↔ опір за B-моделлю","Датчики","ntc",listOf(true,false).map {temperature->mode(if(temperature) "Температура → опір" else "Опір → температура",field("Опір при 25°C","Ом","10k"),field("B-коефіцієнт","K","3950"),if(temperature) field("Температура","°C","25") else field("Опір","Ом","10k")) {v->SensorMath.ntc(v[0],v[1],v[2],temperature)}}),
    WorkbenchTool("shunt","Вимірювальний шунт","Опір, втрати та температурна похибка","Датчики","shunt",listOf(mode("Підбір шунта",field("Струм","А","5"),field("Падіння напруги","В","50m"),field("Допуск","%","1"),field("ТКО","ppm/°C","50"),field("Зміна температури","°C","40")) {v->SensorMath.shunt(v[0],v[1],v[2],v[3],v[4])})),
    WorkbenchTool("awg","Розмір проводу AWG","Діаметр і переріз в обидва боки","PCB","awg",listOf(mode("AWG → розмір",field("Номер AWG","AWG","18")) {v->ConductorMath.awg(v[0])},mode("Переріз → AWG",field("Переріз","мм²","0.823")) {v->ConductorMath.awgFromArea(v[0])})),
    WorkbenchTool("wire","Падіння на проводі","Мідь / алюміній · прямий і зворотний","PCB","wire",listOf(false,true).flatMap {al->listOf(false,true).map {loop->mode("${if(al) "Алюміній" else "Мідь"} · ${if(loop) "петля" else "один провід"}",field("Довжина в один бік","м","2"),field("Переріз","мм²","0.823"),field("Струм","А","2"),field("Температура","°C","20")) {v->ConductorMath.wire(v[0],v[1],v[2],v[3],al,loop)}}}),
    WorkbenchTool("trace","Опір PCB-доріжки","Мідь · опір, падіння та втрати","PCB","trace",listOf(mode("Постійний струм",field("Довжина","м","50m"),field("Ширина","м","1m"),field("Товщина міді","м","35u"),field("Струм","А","1"),field("Температура","°C","20")) {v->ConductorMath.trace(v[0],v[1],v[2],v[3],v[4])})),
    WorkbenchTool("trace-width","Ширина PCB-доріжки","Попередня оцінка за IPC-2221","PCB","trace-width",listOf(false,true).map {internal->mode(if(internal) "Внутрішній шар" else "Зовнішній шар",field("Струм","А","1"),field("Допустимий нагрів ΔT","°C","10"),field("Товщина міді","м","35u")) {v->ConductorMath.traceWidth(v[0],v[1],v[2],internal)}}),
    WorkbenchTool("pad-centres","Край ↔ центр пада","Габарит, центри та внутрішній зазор","PCB","pad-centres",listOf(mode("Зовнішній габарит → центри",field("Зовнішній габарит","мм","2.9"),field("Довжина одного пада","мм","0.95")) {v->PadLayout.edgeToCentre(v[0],v[1])},mode("Центри → зовнішній габарит",field("Відстань між центрами","мм","1.95"),field("Довжина одного пада","мм","0.95")) {v->positive(v[0],v[1]);require(v[0]>=v[1]) {"Пади перекриваються"};Calculation(listOf(Measure("Зовнішній габарит",v[0]+v[1],"мм"),Measure("Внутрішній зазор",v[0]-v[1],"мм"),Measure("Координати центрів ±",v[0]/2,"мм")))})),
    WorkbenchTool("dbm","dBm / потужність / напруга","З урахуванням опору навантаження","RF","dbm",listOf(true,false).map {dbm->mode(if(dbm) "dBm → Вт / RMS" else "Вт → dBm / RMS",if(dbm) field("Рівень","dBm","0") else field("Потужність","Вт","1m"),field("Опір навантаження","Ом","50")) {v->RadioMath.power(v[0],v[1],dbm)}}),
    WorkbenchTool("db","Децибели й відношення","Потужність або амплітуда","RF","db",listOf(false,true).flatMap {voltage->listOf(true,false).map {fromDb->mode("${if(voltage) "Напруга" else "Потужність"} · ${if(fromDb) "dB → ×" else "× → dB"}",field(if(fromDb) "Рівень" else "Відношення",if(fromDb) "dB" else "×",if(fromDb) "6" else "2")) {v->RadioMath.decibels(v[0],voltage,fromDb)}}}),
    WorkbenchTool("reflection","КСХН і відбиття","Γ, return loss та відбита потужність","RF","reflection",listOf("КСХН","Return loss","Модуль Γ").mapIndexed {i,label->mode(label,field(label,if(i==1) "dB" else "",listOf("2","20","0.1")[i])) {v->RadioMath.reflection(v[0],i)}}),
    WorkbenchTool("antenna","Довжина хвилі й антени","λ, чверть хвилі та диполь","RF","antenna",listOf(mode("Геометрична оцінка",field("Частота","Гц","868M"),field("Коефіцієнт укорочення","","0.95")) {v->RadioMath.antenna(v[0],v[1])}))
)
val groupOrder=listOf("Загальне","Компоненти","Сигнали","Датчики","PCB","RF")
