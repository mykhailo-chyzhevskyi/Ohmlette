package ua.chyzhevskyi.ohmlette.calculations.signals

import kotlin.math.*

data class ScopeChannel(val label: String, val sample: (Double) -> Double)
data class ScopeFrame(val span: Double, val extent: Double, val channels: List<ScopeChannel>, val marker: Double? = null, val frequency: Double? = null) {
    init { require(span.isFinite() && span > 0 && extent.isFinite() && extent > 0) }
}

/** Ideal time-domain signals. Animation speed never changes these physical times. */
object ScopeMath {
    fun wave(t: Double, frequency: Double, amplitude: Double, offset: Double, shape: Int, duty: Double = 50.0): Double {
        require(frequency.isFinite() && frequency > 0 && amplitude.isFinite() && amplitude >= 0 && offset.isFinite() && duty in 0.0..100.0)
        val p = (t * frequency).let { it - floor(it) }
        val y = when (shape) {
            0 -> sin(2 * PI * p)
            1 -> if (p < .5) 1.0 else -1.0
            2 -> 1 - 4 * abs(p - .5)
            else -> if (p < duty / 100) 1.0 else 0.0
        }
        return offset + amplitude * y
    }
    fun waveform(f: Double, a: Double, dc: Double, shape: Int, duty: Double): ScopeFrame {
        wave(0.0,f,a,dc,shape,duty)
        return ScopeFrame(2/f,max(abs(dc)+a,1e-9),listOf(ScopeChannel("CH1 · сигнал") {wave(it,f,a,dc,shape,duty)}),frequency=f)
    }
    fun phase(f: Double, delay: Double): ScopeFrame {
        require(f.isFinite() && f>0 && delay.isFinite() && (f*delay).isFinite())
        return ScopeFrame(2/f,1.0,listOf(ScopeChannel("CH1 · опорний") {sin(2*PI*(it*f))},ScopeChannel("CH2 · зсунутий") {sin(2*PI*(it*f-(f*delay)%1))}),frequency=f)
    }
    fun rc(r:Double,c:Double,start:Double,end:Double,t:Double):ScopeFrame {
        val result=SignalMath.rc(r,c,start,end,t,false)
        val tau=result.values[1].value
        return ScopeFrame(max(5*tau,t).coerceAtMost(100*tau),max(max(abs(start),abs(end)),1e-9),
            listOf(ScopeChannel("CH1 · напруга C") {end+(start-end)*exp(-it/tau)}),t)
    }
    fun pwm(r:Double,c:Double,f:Double,duty:Double,low:Double,high:Double):ScopeFrame {
        val result=SignalMath.pwm(r,c,f,duty,low,high)
        val vmin=result.values[1].value;val vmax=result.values[2].value;val period=1/f;val on=duty/100*period;val tau=r*c
        return ScopeFrame(3*period,max(max(abs(low),abs(high)),1e-9),listOf(
            ScopeChannel("CH1 · PWM") {wave(it,f,high-low,low,3,duty)},
            ScopeChannel("CH2 · після RC") {t->
                val p=(t/period-floor(t/period))*period
                when {duty==0.0->low;duty==100.0->high;p<on->high+(vmin-high)*exp(-p/tau);else->low+(vmax-low)*exp(-(p-on)/tau)}
            }),frequency=f)
    }
    fun filter(f:Double,cutoff:Double,a:Double,high:Boolean):ScopeFrame {
        require(listOf(f,cutoff,a).all {it.isFinite() && it>0})
        val ratio=f/cutoff
        val gain=if(high) ratio/hypot(1.0,ratio) else 1/hypot(1.0,ratio)
        val phase=(if(high) PI/2 else 0.0)-atan(ratio)
        return ScopeFrame(2/f,a,listOf(ScopeChannel("CH1 · вхід") {a*sin(2*PI*it*f)},ScopeChannel("CH2 · вихід") {a*gain*sin(2*PI*it*f+phase)}),frequency=f)
    }
}
