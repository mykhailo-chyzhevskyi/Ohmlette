package ua.chyzhevskyi.ohmlette.tools

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class ScopeScaleTest {
    @Test fun stepsAcrossEngineeringDecades() {
        assertEquals(2.0,ScopeScale.step(1.0,true),1e-12)
        assertEquals(5.0,ScopeScale.step(2.0,true),1e-12)
        assertEquals(10.0,ScopeScale.step(5.0,true),1e-12)
        assertEquals(.5,ScopeScale.step(1.0,false),1e-12)
        assertEquals(.002,ScopeScale.step(.003,false),1e-12)
        assertEquals(.005,ScopeScale.step(.003,true),1e-12)
    }
    @Test fun exactStepRoundTripAndFloatingPointTolerance() {
        listOf(1e-12,2e-9,5e-3,1.0,2e6,5e12).forEach {v->assertEquals(v,ScopeScale.step(ScopeScale.step(v,true),false),abs(v)*1e-9)}
        assertEquals(5.0,ScopeScale.step(2.00000000001,true),1e-10)
    }
    @Test fun cursorTimeClampsAndZeroDeltaIsNotFrequency() {
        assertEquals(0.0,ScopeScale.cursorTime(-1f,2.0),0.0)
        assertEquals(2.0,ScopeScale.cursorTime(2f,2.0),0.0)
        assertEquals(.5,ScopeScale.cursorTime(.25f,2.0),0.0)
        assertNull(ScopeScale.reciprocalDelta(1.0,1.0))
        assertEquals(1000.0,ScopeScale.reciprocalDelta(0.0,.001)!!,1e-9)
    }
    @Test(expected=IllegalArgumentException::class) fun invalidScaleRejected() {ScopeScale.step(0.0,true)}
    @Test fun finiteBoundaryStepsDoNotThrowOrOverflow() {
        assertEquals(Double.MAX_VALUE,ScopeScale.step(Double.MAX_VALUE,true),0.0)
        assertEquals(Double.MIN_VALUE,ScopeScale.step(Double.MIN_VALUE,false),0.0)
        assertTrue(ScopeScale.step(Double.MAX_VALUE,false).isFinite())
        assertTrue(ScopeScale.step(Double.MIN_VALUE,true)>0)
    }
}
