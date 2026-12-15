package ua.chyzhevskyi.ohmlette.calculations.components

import ua.chyzhevskyi.ohmlette.Engineering
import kotlin.math.*

object Marking {
    fun resistor(code:String):Double {
        val s=code.trim()
        require(s.isNotEmpty()) {"Введіть маркування"}
        if(s.matches(Regex("0{1,4}"))) return 0.0
        if(s.matches(Regex("[0-9]+[RrKkM][0-9]+"))) return Engineering.parse(s)
        if(s.matches(Regex("[0-9]{2}[A-FHRSXYZ]",RegexOption.IGNORE_CASE))) {
            val index=s.take(2).toInt();require(index in 1..96) {"Код EIA-96: від 01 до 96"}
            val multiplier=mapOf('Z' to .001,'Y' to .01,'R' to .01,'X' to .1,'S' to .1,'A' to 1.0,'B' to 10.0,'H' to 10.0,'C' to 100.0,'D' to 1000.0,'E' to 10000.0,'F' to 100000.0).getValue(s.last().uppercaseChar())
            return Engineering.seriesValues(96)[index-1]*100*multiplier
        }
        require(s.matches(Regex("[0-9]{3,4}"))) {"Приклади: 472, 1002, 4R7, 01C"}
        val power=s.last().digitToInt();require(power<=8) {"Множник 9 не підтримується: перевірте систему маркування"}
        return s.dropLast(1).toDouble()*10.0.pow(power)
    }
    fun capacitor(code:String):Double {
        val s=code.trim().uppercase();require(s.matches(Regex("[0-9]{3}[JKLM]?$"))) {"Код у пікофарадах: наприклад 104 або 104K"}
        val power=s[2].digitToInt();require(power<=8) {"Множник 9 неоднозначний"}
        return s.take(2).toDouble()*10.0.pow(power)*1e-12
    }
    val colours=listOf("Чорний","Коричневий","Червоний","Помаранчевий","Жовтий","Зелений","Синій","Фіолетовий","Сірий","Білий","Золотий","Срібний")
    fun bands(digits:List<Int>,multiplier:Int,tolerance:Double):Pair<Double,Double> {
        require(digits.size in 2..3 && digits.all {it in 0..9} && digits.first()!=0)
        require(multiplier in -2..9 && tolerance>0 && tolerance<=20)
        return digits.fold(0) {n,d->n*10+d}*10.0.pow(multiplier) to tolerance
    }
}
