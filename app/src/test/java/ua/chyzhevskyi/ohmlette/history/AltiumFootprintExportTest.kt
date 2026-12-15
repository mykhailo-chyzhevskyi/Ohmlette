package ua.chyzhevskyi.ohmlette.history

import org.junit.Test
import org.junit.Assert.*
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class AltiumFootprintExportTest {
    private fun pads()=listOf(CopperPad("1","rect",-.95,-.975,.56,.95,0.0,0.0),CopperPad("2","rect",.95,-.975,.56,.95,0.0,0.0),CopperPad("3","rect",0.0,.975,.56,.95,0.0,0.0))
    @Test fun mmCoordinatesArePreservedAndSmdUsesTop() {
        val s=AltiumFootprintExport.script("BZX84",pads())
        assertTrue(s.contains("Pad.Y := MMsToCoord(-0.975);"))
        assertEquals(3,Regex("Pad.Layer := eTopLayer;").findAll(s).count())
        assertFalse(s.contains("eMultiLayer;"))
        assertTrue(s.contains("GetComponentByName"))
    }
    @Test fun drillShapeAndRotationExport() {
        val p=CopperPad("A1","oval",0.0,0.0,2.0,1.0,-90.0,.5)
        val s=AltiumFootprintExport.script("Test",listOf(p))
        assertTrue(s.contains("eRounded"));assertTrue(s.contains("Pad.Layer := eMultiLayer;"))
        assertTrue(s.contains("MMsToCoord(0.5)"));assertTrue(s.contains("Pad.Rotation := 270;"))
    }
    @Test fun currentCorrectionsAreExported() {
        val s=AltiumFootprintExport.script("BZX84",pads().map {if(it.number=="2") it.copy(width=.60) else it})
        assertTrue(s.contains("Pad.TopXSize := MMsToCoord(0.6);"))
    }
    @Test fun duplicateAndScriptInjectionRejected() {
        for(p in listOf(pads()[0],pads()[1].copy(number="1'); Exit; //"))) {
            try {AltiumFootprintExport.script("Test",listOf(p,p));fail("must reject") } catch(_:IllegalArgumentException) {}
        }
    }
    @Test fun rotatedCollisionBlocked() {
        val a=CopperPad("1","rect",0.0,0.0,2.0,.5,45.0,0.0)
        val b=a.copy(number="2",x=.1)
        assertFalse(AltiumFootprintExport.overlaps(listOf(a,b)).isEmpty())
        try {AltiumFootprintExport.script("Test",listOf(a,b));fail("must reject")} catch(_:IllegalArgumentException) {}
    }
    @Test fun zipHasProjectScriptEvidenceAndGuide() {
        val out=ByteArrayOutputStream();AltiumFootprintExport.write(out,"BZX84",pads(),"{\"pads\":[]}")
        val entries=mutableMapOf<String,String>()
        ZipInputStream(out.toByteArray().inputStream()).use {z->while(true) {val entry=z.nextEntry?:break;entries[entry.name]=z.readBytes().toString(Charsets.UTF_8)}}
        assertEquals(setOf("Ohmlette.pas","Ohmlette.PrjScr","pads.json","pads.tsv","README.txt"),entries.keys)
        assertTrue(entries.getValue("Ohmlette.PrjScr").contains("DocumentPath=Ohmlette.pas"))
        assertTrue(entries.getValue("pads.tsv").contains("1\t-0.95\t-0.975\t0.56\t0.95"))
    }

    @Test fun soicRowsKeepPinNumbersAndOrientation() {
        val pads=(0..3).map {CopperPad((it+1).toString(),"oval",-2.7,1.905-it*1.27,1.5,.6,0.0,0.0)}+
            (0..3).map {CopperPad((it+5).toString(),"oval",2.7,-1.905+it*1.27,1.5,.6,0.0,0.0)}
        val script=AltiumFootprintExport.script("SOIC8",pads)
        assertEquals(8,Regex("Pad := PCBServer.PCBObjectFactory").findAll(script).count())
        assertTrue(script.contains("Pad.Name := '8';"))
        assertEquals(8,Regex("Pad.TopShape := eRounded;").findAll(script).count())
    }
    @Test fun qfnExposedPadIncludedWithoutRenumbering() {
        val pads=mutableListOf<CopperPad>()
        for(i in 0..7) {
            val x=-1.75+i*.5
            pads.add(CopperPad((i+1).toString(),"rect",-2.6,-x,.8,.25,0.0,0.0))
            pads.add(CopperPad((i+9).toString(),"rect",x,-2.6,.25,.8,0.0,0.0))
            pads.add(CopperPad((i+17).toString(),"rect",2.6,x,.8,.25,0.0,0.0))
            pads.add(CopperPad((i+25).toString(),"rect",-x,2.6,.25,.8,0.0,0.0))
        }
        pads.add(CopperPad("33","rect",0.0,0.0,3.0,3.0,0.0,0.0))
        val script=AltiumFootprintExport.script("QFN32_EP",pads)
        assertEquals(33,Regex("Pad := PCBServer.PCBObjectFactory").findAll(script).count())
        assertTrue(script.contains("Pad.Name := '33';"))
    }
    @Test fun nonFiniteGeometryAndInvalidCircleBlocked() {
        for(pad in listOf(pads()[0].copy(x=Double.NaN),pads()[0].copy(shape="circle"))) {
            try {AltiumFootprintExport.script("TEST",listOf(pad));fail("invalid geometry accepted")} catch(_:IllegalArgumentException) {}
        }
    }
}
