package ua.chyzhevskyi.ohmlette.history

import kotlin.math.*

data class PadBounds(val left:Double,val bottom:Double,val right:Double,val top:Double) {
    val width get()=right-left
    val height get()=top-bottom
    val centreX get()=(left+right)/2
    val centreY get()=(bottom+top)/2
}

/** Shared world-space geometry: millimetres, X right, Y up. */
object FootprintGeometry {
    fun bounds(pads:List<CopperPad>):PadBounds {
        require(pads.isNotEmpty())
        val boxes=pads.map {p->
            val t=Math.toRadians(p.rotation);val c=abs(cos(t));val s=abs(sin(t))
            val dx=(p.width*c+p.height*s)/2;val dy=(p.width*s+p.height*c)/2
            PadBounds(p.x-dx,p.y-dy,p.x+dx,p.y+dy)
        }
        return PadBounds(boxes.minOf {it.left},boxes.minOf {it.bottom},boxes.maxOf {it.right},boxes.maxOf {it.top})
    }
    /** Blank canvas must not select an unrelated nearest pad. */
    fun hit(pads:List<CopperPad>,x:Double,y:Double,tolerance:Double):Int? = pads.indices
        .filter {i->
            val p=pads[i];val t=Math.toRadians(p.rotation)
            val lx=(x-p.x)*cos(t)+(y-p.y)*sin(t)
            val ly=-(x-p.x)*sin(t)+(y-p.y)*cos(t)
            val a=p.width/2;val b=p.height/2
            if(p.shape=="rect") abs(lx)<=a+tolerance && abs(ly)<=b+tolerance
            else {
                val radius=min(a,b)
                val dx=if(a>b) (abs(lx)-(a-radius)).coerceAtLeast(0.0) else abs(lx)
                val dy=if(b>a) (abs(ly)-(b-radius)).coerceAtLeast(0.0) else abs(ly)
                hypot(dx,dy)<=radius+tolerance
            }
        }.minByOrNull {i->hypot(x-pads[i].x,y-pads[i].y)}
}
