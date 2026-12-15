package ua.chyzhevskyi.ohmlette.calculations

import org.junit.Assert.*
import org.junit.Test
import ua.chyzhevskyi.ohmlette.Engineering
import ua.chyzhevskyi.ohmlette.calculations.core.EngineeringExpression as Expr
import ua.chyzhevskyi.ohmlette.calculations.components.*
import ua.chyzhevskyi.ohmlette.calculations.signals.SignalMath
import ua.chyzhevskyi.ohmlette.calculations.sensors.*
import ua.chyzhevskyi.ohmlette.calculations.pcb.*
import ua.chyzhevskyi.ohmlette.calculations.rf.RadioMath
import kotlin.math.*

class WorkbenchMathTest {
    private fun invalid(block:()->Unit) {assertTrue(runCatching(block).isFailure)}
    @Test fun engineeringExpression() {assertEquals(159.154943091895,Expr.evaluate("1/(2*pi*10k*100n)"),1e-10)}
    @Test fun embeddedAndComma() {assertEquals(4702.2,Expr.evaluate("4k7+2R2"),1e-9);assertEquals(4700.0,Expr.evaluate("4,7k"),1e-9)}
    @Test fun scientificAndFunctions() {assertEquals(4.0,Expr.evaluate("sqrt(9)+1e-3*1k"),1e-9);assertEquals(2.0,Expr.evaluate("max(1;2)"),0.0)}
    @Test fun ansAndPrecedence() {assertEquals(7.0,Expr.evaluate("1+2*3"),0.0);assertEquals(8.0,Expr.evaluate("ans*2",4.0),0.0);assertEquals(512.0,Expr.evaluate("2^3^2"),0.0)}
    @Test fun rejectBadExpressions() {listOf("1/0","sqrt(-1)","1e999","unknown(1)","(".repeat(33)+"1"+")".repeat(33)).forEach {invalid {Expr.evaluate(it)}}}
    @Test fun nominalSmallCapacitance() {assertEquals(100e-12,Engineering.nearest(99e-12,24).first().resistance,1e-24)}
    @Test fun smdMarkings() {assertEquals(4700.0,Marking.resistor("472"),0.0);assertEquals(10000.0,Marking.resistor("01C"),0.0);assertEquals(4.7,Marking.resistor("4R7"),1e-12);assertEquals(100e-9,Marking.capacitor("104K"),1e-20)}
    @Test fun nestedNetworkAndTolerance() {
        val n=NetworkNode.Group(Connection.SERIES,listOf(NetworkNode.Part("1k","1"),NetworkNode.Group(Connection.PARALLEL,listOf(NetworkNode.Part("2k","1"),NetworkNode.Part("2k","1")))))
        val r=PassiveNetwork.calculate(n,ComponentKind.RESISTOR);assertEquals(2000.0,r.nominal,1e-9);assertEquals(1980.0,r.minimum,1e-9);assertEquals(2020.0,r.maximum,1e-9);assertEquals(3,r.parts)
    }
    @Test fun capacitorTopologyIsReversed() {val n=NetworkNode.Group(Connection.SERIES,listOf(NetworkNode.Part("1u","0"),NetworkNode.Part("1u","0")));assertEquals(.5e-6,PassiveNetwork.calculate(n,ComponentKind.CAPACITOR).nominal,1e-18)}
    @Test fun networkEmptyAndInvalidTolerance() {invalid {PassiveNetwork.calculate(NetworkNode.Group(Connection.SERIES,emptyList()),ComponentKind.RESISTOR)};invalid {PassiveNetwork.calculate(NetworkNode.Part("1k","100"),ComponentKind.RESISTOR)}}
    @Test fun rcWithInitialVoltageAndInverse() {
        val v=SignalMath.rc(10000.0,100e-6,2.0,5.0,1.0,false).values.first().value
        assertEquals(5-3/Math.E,v,1e-12);assertEquals(1.0,SignalMath.rc(10000.0,100e-6,2.0,5.0,v,true).values.first().value,1e-12)
        invalid {SignalMath.rc(1.0,1.0,0.0,5.0,5.0,true)}
    }
    @Test fun filterCutoffAndInverse() {assertEquals(159.1549430919,SignalMath.filter(10000.0,100e-9,1.0,0,false,false).values.first().value,1e-9);assertEquals(10000.0,SignalMath.filter(1.0,100e-9,159.1549430919,1,false,true).values[1].value,1e-6)}
    @Test fun pwmLimitsAndMean() {val r=SignalMath.pwm(10000.0,1e-6,1000.0,50.0,0.0,5.0);assertEquals(2.5,r.values[0].value,1e-12);assertTrue(r.values[1].value<2.5 && r.values[2].value>2.5);assertEquals(5.0,SignalMath.pwm(1.0,1.0,1000.0,100.0,0.0,5.0).values[0].value,0.0)}
    @Test fun rmsIncludesDc() {assertEquals(sqrt(3.0),SignalMath.waveform(2.0,1.0,50.0,0).values[0].value,1e-12);assertEquals(2.5,SignalMath.waveform(5.0,0.0,25.0,3).values[0].value,1e-12)}
    @Test fun ntcRoundTrip() {val r=SensorMath.ntc(10000.0,3950.0,85.0,true).values[1].value;assertEquals(85.0,SensorMath.ntc(10000.0,3950.0,r,false).values[0].value,1e-9);assertEquals(10000.0,SensorMath.ntc(10000.0,3950.0,25.0,true).values[1].value,1e-9)}
    @Test fun thermistorTableSortedAndLogInterpolated() {
        val p=ThermistorTable.parse("T;R\n50;1k\n0;10k\n25;3k")
        assertEquals(0.0,p.first().temperature,0.0);val r=ThermistorTable.interpolate(p,12.5,true);assertEquals(sqrt(10000.0*3000),r,1e-8);assertEquals(12.5,ThermistorTable.interpolate(p,r,false),1e-9)
        invalid {ThermistorTable.interpolate(p,-1.0,true)};invalid {ThermistorTable.parse("0;10k\n0;5k")}
    }
    @Test fun awgAndWire() {val a=ConductorMath.awg(18.0).values[1].value;assertEquals(.823,a,.001);assertEquals(18.0,ConductorMath.awgFromArea(a).values.first().value,1e-10);assertEquals(.034482,ConductorMath.wire(1.0,1.0,1.0,20.0,false,true).values[0].value,1e-12)}
    @Test fun pcbResistanceAndPadCentres() {assertEquals(.02463,ConductorMath.trace(.05,.001,35e-6,1.0,20.0).values[0].value,1e-10);assertEquals(.975,PadLayout.edgeToCentre(2.9,.95).values[1].value,1e-12)}
    @Test fun padRowsNumberingAndOverlap() {val p=PadLayout.rows(4,1.27,5.4,1.5,.6,true);assertEquals(8,p.size);assertEquals("8",p.last().number);assertEquals(1.905,p.last().y,1e-12)}
    @Test fun dbmAndReflection() {assertEquals(1.0,RadioMath.power(30.0,50.0,true).values[0].value,1e-12);val r=RadioMath.reflection(2.0,0);assertEquals(1.0/3,r.values[0].value,1e-12);assertEquals(11.111111,r.values[2].value,1e-5)}

    @Test fun loraSemtechExample() {assertEquals(.056576,RadioMath.lora(7.0,125000.0,1.0,20.0,8.0,true,false).values[0].value,1e-12)}
    @Test fun attenuationAfterRoundingIsClose() {for(pi in listOf(false,true)) {val r=RadioMath.attenuator(10.0,50.0,pi);assertEquals(10.0,r.values.last().value,.4)}}
    @Test fun radioFreeSpaceBudget() {val r=RadioMath.link(14.0,2.0,2.0,2.0,-120.0,868e6,1000.0);assertEquals(91.218, r.values[2].value,.01);assertEquals(44.782,r.values[1].value,.01)}
    @Test fun allCatalogModesHaveValidDefaults() {
        ua.chyzhevskyi.ohmlette.tools.workbenchTools.forEach {tool->tool.modes.forEach {mode->
            val result=mode.calculate(mode.fields.map {Engineering.parse(it.initial)})
            assertTrue(tool.id+" / "+mode.title,result.values.isNotEmpty() && result.values.all {it.value.isFinite()})
        }}
    }
    @Test fun nearestBracketsAreDifferentAtExactNominal() {val r=Engineering.bracket(1000.0,24);assertEquals(1000.0,r[1].resistance,0.0);assertTrue(r[0].resistance<1000 && r[2].resistance>1000)}
    @Test fun rejectInvalidLoraAndPadValues() {invalid {RadioMath.lora(6.0,125000.0,1.0,20.0,8.0,true,false)};invalid {PadLayout.edgeToCentre(1.0,.8)};invalid {ConductorMath.awg(18.5)}}
}
