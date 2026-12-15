package ua.chyzhevskyi.ohmlette.calculations.sensors

import ua.chyzhevskyi.ohmlette.calculations.core.*
import kotlin.math.*

object SensorMath {
    fun ntc(r25:Double,beta:Double,value:Double,temperatureInput:Boolean):Calculation {
        positive(r25,beta);finite(value)
        val temp:Double;val resistance:Double
        if(temperatureInput) {require(value> -273.15) {"Температура має бути вищою за абсолютний нуль"};temp=value;resistance=r25*exp(beta*(1/(value+273.15)-1/298.15))}
        else {positive(value);resistance=value;val inverse=1/298.15+ln(value/r25)/beta;positive(inverse);temp=1/inverse-273.15}
        return Calculation(listOf(Measure("Температура",temp,"°C"),Measure("Опір NTC",resistance,"Ом")),listOf("B-модель із R₂₅ при 25°C. B має відповідати температурному діапазону виробника."),Plot("NTC · B-модель",(-20..100).map {it.toDouble() to r25*exp(beta*(1/(it+273.15)-1/298.15))},"°C","Ом"))
    }
    fun shunt(current:Double,drop:Double,tolerance:Double,tcr:Double,delta:Double):Calculation {
        positive(current,drop);require(tolerance in 0.0..99.0 && tcr>=0 && delta>=0) {"Допуск 0…99%; ТКО та ΔT невід’ємні"}
        val r=drop/current;val error=tolerance+tcr*delta/10000
        return Calculation(listOf(Measure("Опір шунта",r,"Ом"),Measure("Втрати при заданому струмі",current*drop,"Вт"),Measure("Оцінка похибки опору",error,"%")),listOf("ТКО заданий у ppm/°C; похибки допуску й температурного дрейфу складені за найгіршим випадком. Контактний опір та самонагрів не враховані."))
    }
}

data class ThermistorPoint(val temperature:Double,val resistance:Double)
object ThermistorTable {
    fun parse(text:String,temperatureColumn:Int=0,resistanceColumn:Int=1):List<ThermistorPoint> {
        require(text.length<=200000 && temperatureColumn>=0 && resistanceColumn>=0 && temperatureColumn!=resistanceColumn)
        val lines=text.lineSequence().map {it.trim()}.filter {it.isNotEmpty() && !it.startsWith('#')}.toList()
        require(lines.size in 2..2001) {"Потрібна таблиця від 2 до 2000 точок"}
        val separator=when {lines.first().contains('\t')->"\t";lines.first().contains(';')->";";lines.first().contains(',')->",";else->null}
        val result=mutableListOf<ThermistorPoint>()
        lines.forEachIndexed {i,line->
            val cells=if(separator!=null) line.split(separator).map {it.trim().trim('"')} else line.split(Regex("\\s+"))
            require(cells.size>max(temperatureColumn,resistanceColumn)) {"Рядок ${i+1}: немає вибраних колонок"}
            val parsed=runCatching {ThermistorPoint(EngineeringExpression.evaluate(cells[temperatureColumn]),EngineeringExpression.evaluate(cells[resistanceColumn]))}
            if(parsed.isFailure && i==0 && cells[temperatureColumn].lowercase().contains(Regex("temp|темп|^t(?:_|$)|°c")) && cells[resistanceColumn].lowercase().contains(Regex("res|опір|^r(?:_|$)|ohm"))) return@forEachIndexed
            val point=parsed.getOrElse {error("Рядок ${i+1}: некоректні числа")}
            require(point.temperature> -273.15 && point.resistance>0) {"Рядок ${i+1}: недопустима температура або опір"}
            result.add(point)
        }
        val sorted=result.sortedBy {it.temperature};require(sorted.size>=2)
        require(sorted.zipWithNext().all {(a,b)->a.temperature<b.temperature && a.resistance>b.resistance}) {"Для NTC температури мають бути унікальними, а опір — спадати зі зростанням температури"}
        return sorted
    }
    fun interpolate(points:List<ThermistorPoint>,value:Double,temperatureInput:Boolean):Double {
        finite(value)
        val sorted=if(temperatureInput) points else points.reversed()
        fun x(p:ThermistorPoint)=if(temperatureInput) p.temperature else ln(p.resistance)
        fun y(p:ThermistorPoint)=if(temperatureInput) ln(p.resistance) else p.temperature
        val v=if(temperatureInput) value else {positive(value);ln(value)}
        require(v in x(sorted.first())..x(sorted.last())) {"Значення поза таблицею; екстраполяцію вимкнено"}
        val i=sorted.indexOfLast {x(it)<=v}.coerceAtMost(sorted.lastIndex-1)
        val a=sorted[i];val b=sorted[i+1];val result=y(a)+(v-x(a))/(x(b)-x(a))*(y(b)-y(a))
        return if(temperatureInput) exp(result) else result
    }
}
