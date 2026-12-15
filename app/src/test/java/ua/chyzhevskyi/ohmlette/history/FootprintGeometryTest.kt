package ua.chyzhevskyi.ohmlette.history

import org.junit.Test
import org.junit.Assert.*

class FootprintGeometryTest {
    private val pads=listOf(CopperPad("1","rect",-.95,-.975,.56,.95,0.0,0.0),CopperPad("2","rect",.95,-.975,.56,.95,0.0,0.0),CopperPad("3","rect",0.0,.975,.56,.95,0.0,0.0))
    @Test fun sot23EnvelopeMatchesDrawing() {
        val b=FootprintGeometry.bounds(pads)
        assertEquals(2.46,b.width,1e-9);assertEquals(2.90,b.height,1e-9)
        assertEquals(0.0,b.centreX,1e-9);assertEquals(0.0,b.centreY,1e-9)
    }
    @Test fun rotatedRectSwapsEnvelope() {
        val b=FootprintGeometry.bounds(listOf(pads[0].copy(width=2.0,height=1.0,rotation=90.0)))
        assertEquals(1.0,b.width,1e-9);assertEquals(2.0,b.height,1e-9)
    }
    @Test fun blankCanvasDoesNotSelectNearestPad() {
        assertNull(FootprintGeometry.hit(pads,0.0,0.0,.05))
        assertEquals(0,FootprintGeometry.hit(pads,-.95,-.975,.05))
    }
    @Test fun hitUsesRotatedLocalCoordinates() {
        val p=listOf(pads[0].copy(x=0.0,y=0.0,width=2.0,height=.5,rotation=90.0))
        assertEquals(0,FootprintGeometry.hit(p,0.0,.9,0.0))
        assertNull(FootprintGeometry.hit(p,.9,0.0,0.0))
    }
    @Test fun roundPadDoesNotHitBoundingBoxCorner() {
        val p=listOf(pads[0].copy(x=0.0,y=0.0,width=2.0,height=2.0,shape="circle"))
        assertNull(FootprintGeometry.hit(p,.9,.9,0.0))
        assertEquals(0,FootprintGeometry.hit(p,.5,.5,0.0))
    }
    @Test fun ovalUsesCapsuleNotEllipse() {
        val p=listOf(pads[0].copy(x=0.0,y=0.0,width=4.0,height=2.0,shape="oval"))
        assertEquals(0,FootprintGeometry.hit(p,1.5,.5,0.0))
        assertNull(FootprintGeometry.hit(p,1.9,.9,0.0))
    }
}
