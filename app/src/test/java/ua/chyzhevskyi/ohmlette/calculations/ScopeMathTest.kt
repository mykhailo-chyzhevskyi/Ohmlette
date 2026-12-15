package ua.chyzhevskyi.ohmlette.calculations

import org.junit.Assert.*
import org.junit.Test
import ua.chyzhevskyi.ohmlette.calculations.signals.*
import kotlin.math.*

class ScopeMathTest {
    @Test fun amplitudeOffsetAndFrequency() {
        assertEquals(6.0,ScopeMath.wave(.00025,1000.0,5.0,1.0,0),1e-12)
        assertEquals(1.0,ScopeMath.wave(.00025,2000.0,5.0,1.0,0),1e-12)
    }
    @Test fun phasePreservesSignedDelay() {
        val f=ScopeMath.phase(1000.0,.00025)
        assertEquals(-1.0,f.channels[1].sample(0.0),1e-12)
        assertEquals(1.0,ScopeMath.phase(1000.0,-.00025).channels[1].sample(0.0),1e-12)
    }
    @Test fun waveformRmsMatchesCalculator() {
        for(shape in 0..3) {
            val n=20000;val values=(0 until n).map {ScopeMath.wave((it+.5)/n/1000,1000.0,3.0,1.0,shape,25.0)}
            val expected=SignalMath.waveform(3.0,1.0,25.0,shape).values[0].value
            assertEquals(expected,sqrt(values.sumOf {it*it}/n),1e-6)
        }
    }
    @Test fun pwmFilteredEndpointsAndPeriodicity() {
        val f=ScopeMath.pwm(1000.0,1e-6,1000.0,25.0,0.0,5.0)
        val result=SignalMath.pwm(1000.0,1e-6,1000.0,25.0,0.0,5.0)
        assertEquals(result.values[1].value,f.channels[1].sample(0.0),1e-12)
        assertEquals(result.values[2].value,f.channels[1].sample(.00025),1e-12)
        assertEquals(f.channels[1].sample(.0001),f.channels[1].sample(.0011),1e-12)
        assertEquals(0.0,ScopeMath.pwm(1.0,1.0,1000.0,0.0,0.0,5.0).channels[1].sample(0.0),0.0)
        assertEquals(5.0,ScopeMath.pwm(1.0,1.0,1000.0,100.0,0.0,5.0).channels[1].sample(0.0),0.0)
    }
    @Test fun rcShowsPhysicalInitialVoltageAndTau() {
        val f=ScopeMath.rc(10000.0,100e-6,2.0,5.0,1.0)
        assertEquals(2.0,f.channels[0].sample(0.0),0.0)
        assertEquals(5-3/Math.E,f.channels[0].sample(1.0),1e-12)
        assertEquals(1.0,f.marker!!,0.0)
    }
    @Test fun filterAtCutoffHasCorrectGainAndPhase() {
        val low=ScopeMath.filter(1000.0,1000.0,4.0,false)
        assertEquals(-2.0,low.channels[1].sample(0.0),1e-12)
        assertEquals(2.0,ScopeMath.filter(1000.0,1000.0,4.0,true).channels[1].sample(0.0),1e-12)
    }
}
