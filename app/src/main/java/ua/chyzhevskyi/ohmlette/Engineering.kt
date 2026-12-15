package ua.chyzhevskyi.ohmlette

import java.util.Locale
import kotlin.math.*

object Engineering {
    val prefixes = linkedMapOf("п" to -12, "н" to -9, "мк" to -6, "м" to -3, "без префікса" to 0, "к" to 3, "М" to 6, "Г" to 9)
    fun parse(text:String):Double = ua.chyzhevskyi.ohmlette.calculations.core.EngineeringExpression.evaluate(text)
    fun convert(text: String, from: Int, to: Int): Double = (parse(text) * 10.0.pow(from - to)).also {
        require(it.isFinite()) { "Результат завеликий" }
    }
    fun format(value: Double) = String.format(Locale.US, "%.8g", value)
    fun display(value: Double, unit: String): String {
        require(value.isFinite())
        val powers=listOf(-12,-9,-6,-3,0,3,6,9)
        val exponent=if(value==0.0 || unit=="°") 0 else (floor(log10(abs(value))/3).toInt()*3).coerceIn(-12,9)
        val prefix=mapOf(-12 to "п",-9 to "н",-6 to "мк",-3 to "м",0 to "",3 to "к",6 to "М",9 to "Г").getValue(exponent)
        val scaled=value/10.0.pow(exponent)
        val number=java.math.BigDecimal.valueOf(scaled).round(java.math.MathContext(5)).stripTrailingZeros().toPlainString().replace('.', ',')
        return "$number $prefix$unit"
    }
    data class Nominal(val resistance: Double, val errorPercent: Double)
    private val e12 = listOf(10,12,15,18,22,27,33,39,47,56,68,82)
    private val e24 = listOf(10,11,12,13,15,16,18,20,22,24,27,30,33,36,39,43,47,51,56,62,68,75,82,91)
    private val e96 = listOf(100,102,105,107,110,113,115,118,121,124,127,130,133,137,140,143,147,150,154,158,162,165,169,174,178,182,187,191,196,200,205,210,215,221,226,232,237,243,249,255,261,267,274,280,287,294,301,309,316,324,332,340,348,357,365,374,383,392,402,412,422,432,442,453,464,475,487,499,511,523,536,549,562,576,590,604,619,634,649,665,681,698,715,732,750,768,787,806,825,845,866,887,909,931,953,976)
    fun seriesValues(series:Int):List<Double> = when(series) {
        6 -> e12.filterIndexed {i,_->i%2==0}.map {it/10.0}
        12 -> e12.map {it/10.0}
        24 -> e24.map {it/10.0}
        48 -> e96.filterIndexed {i,_->i%2==0}.map {it/100.0}
        96 -> e96.map {it/100.0}
        else -> error("Невідомий ряд")
    }
    fun nearest(target: Double, series: Int): List<Nominal> {
        require(target.isFinite() && target in 1e-15..1e15) { "Номінал має бути від 10⁻¹⁵ до 10¹⁵" }
        val base = seriesValues(series)
        val decade = floor(log10(target)).toInt()
        return (decade-1..decade+1).flatMap { d -> base.map { it * 10.0.pow(d) } }
            .sortedBy { abs(it-target) }.take(3).map { Nominal(it, (it-target)/target*100) }
    }
    fun bracket(target:Double,series:Int):List<Nominal> {
        require(target.isFinite() && target in 1e-15..1e15) {"Вкажіть додатний номінал у межах 10⁻¹⁵…10¹⁵"}
        val decade=floor(log10(target)).toInt()
        val values=(decade-2..decade+2).flatMap {d->seriesValues(series).map {it*10.0.pow(d)}}.sorted()
        val closest=values.minBy {abs(it-target)}
        return listOf(values.last {it<target*(1-1e-12)},closest,values.first {it>target*(1+1e-12)}).map {Nominal(it,(it-target)/target*100)}
    }
}
