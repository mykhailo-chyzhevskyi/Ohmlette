package ua.chyzhevskyi.ohmlette.calculations.signals

import ua.chyzhevskyi.ohmlette.calculations.core.*
import kotlin.math.*

object SignalMath {
    fun rc(r:Double,c:Double,start:Double,end:Double,value:Double,solveTime:Boolean):Calculation {
        positive(r,c);finite(start,end,value);val tau=r*c;positive(tau)
        val t:Double;val v:Double
        if(solveTime) {
            require(start!=end) {"Початкова й кінцева напруги мають відрізнятися"}
            val ratio=(value-end)/(start-end)
            require(ratio>0 && ratio<=1) {"Цільова напруга має лежати між початковою та кінцевою; кінцева досягається лише асимптотично"}
            t=-tau*ln(ratio);v=value
        } else {require(value>=0) {"Час не може бути від’ємним"};t=value;v=end+(start-end)*exp(-t/tau)}
        val range=max(5*tau,t).coerceAtMost(100*tau)
        return Calculation(listOf(Measure(if(solveTime) "Час до цілі" else "Напруга конденсатора",if(solveTime) t else v,if(solveTime) "с" else "В"),Measure("Стала часу τ",tau,"с")),listOf("Ідеальна RC-ланка; V(t) = V∞ + (V₀ − V∞)·exp(−t/RC)."),Plot("Напруга конденсатора",(0..120).map {val x=range*it/120;x to end+(start-end)*exp(-x/tau)},"с","В"))
    }
    fun filter(a:Double,b:Double,f:Double,solve:Int,rl:Boolean,high:Boolean):Calculation {
        positive(a,b,f)
        val r:Double;val component:Double;val cutoff:Double
        // a=R, b=C/L, f=fc; the caller supplies only the two known fields.
        when(solve) {
            1->{component=b;cutoff=f;r=if(rl) 2*PI*f*b else 1/(2*PI*f*b)}
            2->{r=a;cutoff=f;component=if(rl) a/(2*PI*f) else 1/(2*PI*f*a)}
            else->{r=a;component=b;cutoff=if(rl) a/(2*PI*b) else 1/(2*PI*a*b)}
        }
        positive(r,component,cutoff)
        val points=(0..100).map {val x=cutoff*10.0.pow(-2+it*.04);val ratio=x/cutoff;x to 20*log10(if(high) ratio/sqrt(1+ratio*ratio) else 1/sqrt(1+ratio*ratio))}
        return Calculation(listOf(Measure("Частота зрізу",cutoff,"Гц"),Measure("Опір",r,"Ом"),Measure(if(rl) "Індуктивність" else "Ємність",component,if(rl) "Гн" else "Ф")),listOf("Перший порядок, ідеальне джерело, вихід без навантаження; −3,0103 dB на частоті зрізу."),Plot("АЧХ · ${if(high) "ВЧ" else "НЧ"}",points,"Гц","dB",true))
    }
    fun rlc(r:Double,l:Double,c:Double,parallel:Boolean):Calculation {
        positive(r,l,c);val f=1/(2*PI*sqrt(l*c));val q=if(parallel) r*sqrt(c/l) else sqrt(l/c)/r
        return Calculation(listOf(Measure("Резонанс",f,"Гц"),Measure("Добротність Q",q,""),Measure("Смуга f₀/Q",f/q,"Гц")),listOf(if(parallel) "R, L та C паралельно; R описує паралельні втрати." else "R, L та C послідовно; R описує сумарні послідовні втрати."))
    }
    fun pwm(r:Double,c:Double,frequency:Double,duty:Double,low:Double,high:Double):Calculation {
        positive(r,c,frequency);require(duty in 0.0..100.0 && high>low) {"Заповнення 0…100%; верхній рівень > нижнього"}
        val d=duty/100;val tau=r*c;val period=1/frequency;val a=exp(-d*period/tau);val b=exp(-(1-d)*period/tau)
        val denominator=-expm1(-period/tau)
        val vmin=if(d==0.0) low else if(d==1.0) high else low+(high-low)*b*(-expm1(-d*period/tau))/denominator
        val vmax=if(d==0.0) low else if(d==1.0) high else high+(vmin-high)*a
        return Calculation(listOf(Measure("Середня напруга",low+(high-low)*d,"В"),Measure("Мінімум",vmin,"В"),Measure("Максимум",vmax,"В"),Measure("Пульсації Vpp",vmax-vmin,"В")),listOf("Усталений режим ідеальної RC-ланки без навантаження; не модель ЦАП."))
    }
    fun waveform(amplitude:Double,offset:Double,duty:Double,shape:Int):Calculation {
        require(amplitude>=0 && duty in 0.0..100.0);finite(amplitude,offset)
        val d=duty/100
        val mean=if(shape==3) offset+amplitude*d else offset
        val square=when(shape) {0->amplitude*amplitude/2;1->amplitude*amplitude;2->amplitude*amplitude/3;else->amplitude*amplitude*d+2*offset*amplitude*d}
        val rms=sqrt(offset*offset+square)
        return Calculation(listOf(Measure("RMS разом зі зміщенням",rms,"В"),Measure("Середнє",mean,"В"),Measure("Vpp",if(shape==3) {if(d==0.0 || d==1.0) 0.0 else amplitude} else 2*amplitude,"В")),listOf(if(shape==3) "Імпульси між offset і offset+A; D — частка верхнього рівня." else "A — амплітуда від середнього; прямокутник має симетричні ±A та D=50%."))
    }
}
