package ua.chyzhevskyi.ohmlette

import org.junit.Test
import org.junit.Assert.*

class QuickMathTest {
    @Test fun capacitors() {
        val r=QuickMath.calculate("caps",listOf(1e-6,1e-6))
        assertEquals(2e-6,r[0].second,1e-15)
        assertEquals(0.5e-6,r[1].second,1e-15)
    }
    @Test fun rcAtOneTimeConstant() {
        val r=QuickMath.calculate("rc",listOf(10000.0,100e-6,5.0,1.0))
        assertEquals(1.0,r[0].second,1e-12)
        assertEquals(5.0,r[1].second+r[2].second,1e-12)
        assertEquals(3.160602794,r[1].second,1e-8)
    }
    @Test fun energy() {
        val r=QuickMath.calculate("energy",listOf(0.001,12.0,0.01,2.0))
        assertEquals(0.072,r[0].second,1e-12)
        assertEquals(0.02,r[1].second,1e-12)
    }
    @Test fun phaseAndPeriod() {
        val r=QuickMath.calculate("period",listOf(1000.0,0.00025,0.001))
        assertEquals(90.0,r[1].second,1e-12)
        assertEquals(1000.0,r[2].second,1e-12)
    }
    @Test fun reactance() {
        val r=QuickMath.calculate("reactance",listOf(1000.0,100e-9,0.01))
        assertEquals(1591.54943,r[0].second,1e-5)
        assertEquals(62.831853,r[1].second,1e-5)
    }
    @Test(expected=IllegalArgumentException::class) fun zeroFrequencyRejected() {
        QuickMath.calculate("reactance",listOf(0.0,1e-6,0.01))
    }
}
