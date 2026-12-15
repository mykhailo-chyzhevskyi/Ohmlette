package ua.chyzhevskyi.ohmlette.calculations.core

data class Measure(val label:String,val value:Double,val unit:String)
data class Plot(val title:String,val points:List<Pair<Double,Double>>,val xUnit:String="",val yUnit:String="",val logX:Boolean=false)
data class Calculation(val values:List<Measure>,val notes:List<String> = emptyList(),val plot:Plot?=null) {
    init {require(values.all {it.value.isFinite()}) {"Результат виходить за діапазон обчислень"}}
}
fun positive(vararg values:Double) {require(values.all {it.isFinite() && it>0}) {"Введіть додатні скінченні значення"}}
fun finite(vararg values:Double) {require(values.all {it.isFinite()}) {"Введіть скінченні значення"}}
