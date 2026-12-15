package ua.chyzhevskyi.ohmlette.calculations.pcb

import ua.chyzhevskyi.ohmlette.calculations.core.*
import ua.chyzhevskyi.ohmlette.history.CopperPad
import kotlin.math.*

object ConductorMath {
    fun awg(gauge:Double):Calculation {
        require(gauge==floor(gauge) && gauge in -3.0..40.0) {"AWG: ціле від −3 (4/0) до 40; −1 = 00, −2 = 000"}
        val diameter=.127*92.0.pow((36-gauge)/39)
        return Calculation(listOf(Measure("Діаметр",diameter,"мм"),Measure("Переріз",PI*diameter*diameter/4,"мм²")),listOf("Геометрія круглого суцільного провідника; ізоляція не врахована."))
    }
    fun awgFromArea(area:Double):Calculation {
        positive(area);val diameter=sqrt(4*area/PI);val gauge=36-39*ln(diameter/.127)/ln(92.0)
        return Calculation(listOf(Measure("Розрахунковий AWG",gauge,""),Measure("Найближчий цілий AWG",round(gauge),""),Measure("Діаметр",diameter,"мм")),listOf("Результат за геометрією; це не оцінка допустимого струму."))
    }
    fun wire(length:Double,area:Double,current:Double,temp:Double,aluminium:Boolean,loop:Boolean):Calculation {
        positive(length,area);require(current>=0 && temp> -273.15)
        val rho=if(aluminium) .028264 else .017241;val alpha=if(aluminium) .00403 else .00393
        val factor=1+alpha*(temp-20);positive(factor)
        val r=rho*factor*length*(if(loop) 2 else 1)/area
        return Calculation(listOf(Measure("Опір ${if(loop) "петлі" else "проводу"}",r,"Ом"),Measure("Падіння напруги",current*r,"В"),Measure("Втрати",current*current*r,"Вт")),listOf("Переріз у мм², довжина в м; ${if(loop) "довжина в один бік, зворотний провід такого самого перерізу врахований" else "рахується лише один провід"}. Лінійна температурна модель біля 20°C, без контактів і скін-ефекту."))
    }
    fun trace(length:Double,width:Double,thickness:Double,current:Double,temp:Double):Calculation {
        positive(length,width,thickness);require(current>=0 && temp> -273.15)
        val factor=1+.00393*(temp-20);positive(factor)
        val r=1.7241e-8*factor*length/(width*thickness)
        return Calculation(listOf(Measure("Опір доріжки",r,"Ом"),Measure("Падіння напруги",current*r,"В"),Measure("Втрати в міді",current*current*r,"Вт")),listOf("Мідна прямокутна доріжка; постійний струм. Товщина міді задається в метрах, наприклад 35u = 35 мкм. Не визначає допустимий нагрів."))
    }
    fun traceWidth(current:Double,rise:Double,thickness:Double,internal:Boolean):Calculation {
        positive(current,rise,thickness);val areaMils=(current/((if(internal) .024 else .048)*rise.pow(.44))).pow(1/.725)
        val width=areaMils*.0254*.0254/(thickness*1000)
        return Calculation(listOf(Measure("Орієнтовна ширина",width,"мм")),listOf("Емпірична формула IPC-2221: I=k·ΔT^0,44·A^0,725. Це попередня оцінка, не модель IPC-2152; площини, обдув і сусідні доріжки не враховані."))
    }
}
object PadLayout {
    fun edgeToCentre(outer:Double,pad:Double):Calculation {
        positive(outer,pad);require(outer>=2*pad) {"Габарит має вміщувати два пади без перекриття"}
        return Calculation(listOf(Measure("Відстань між центрами",outer-pad,"мм"),Measure("Координати центрів ±",(outer-pad)/2,"мм"),Measure("Зазор між внутрішніми краями",outer-2*pad,"мм")),listOf("Два однакові симетричні пади. Зовнішній габарит задано від зовнішнього краю до зовнішнього краю."))
    }
    fun rows(count:Int,pitch:Double,rowSpan:Double,width:Double,height:Double,twoRows:Boolean):List<CopperPad> {
        require(count in 1..128);positive(pitch,width,height);if(twoRows) positive(rowSpan)
        return if(twoRows) (0 until count).map {i->CopperPad((i+1).toString(),"rect",-rowSpan/2,(count-1)*pitch/2-i*pitch,width,height,0.0,0.0)}+
            (0 until count).map {i->CopperPad((count+i+1).toString(),"rect",rowSpan/2,-(count-1)*pitch/2+i*pitch,width,height,0.0,0.0)}
        else (0 until count).map {i->CopperPad((i+1).toString(),"rect",i*pitch-(count-1)*pitch/2,0.0,width,height,0.0,0.0)}
    }
}
