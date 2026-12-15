package ua.chyzhevskyi.ohmlette.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import ua.chyzhevskyi.ohmlette.Engineering
import kotlin.math.*

/** Physical display steps, independent of Android and signal acquisition. */
internal object ScopeScale {
    fun step(value:Double,up:Boolean):Double {
        require(value.isFinite() && value>0)
        val exponent=floor(log10(value)).toInt()
        val candidates=(exponent-2..exponent+2).flatMap {e->listOf(1.0,2.0,5.0).map {it*10.0.pow(e)}}.filter {it.isFinite() && it>0}.sorted()
        return if(up) candidates.firstOrNull {it>value*(1+1e-10)} ?: Double.MAX_VALUE
        else candidates.lastOrNull {it<value*(1-1e-10)} ?: Double.MIN_VALUE
    }
    fun cursorTime(fraction:Float,span:Double)=fraction.coerceIn(0f,1f)*span
    fun reciprocalDelta(a:Double,b:Double):Double? = abs(b-a).takeIf {it>0 && it.isFinite()}?.let {1/it}?.takeIf {it.isFinite()}
}

/** Shared compact/expanded plot. Cursors refer to model time, never animation time. */
@Composable internal fun ScopeViewport(
    samples:List<List<Double>>,visibleChannels:List<Int>,colours:List<Color>,span:Double,voltsDiv:Double,
    height:Dp,sweep:Float,safe:Boolean,marker:Double?,cursors:Boolean,a:Float,b:Float,
    onCursor:(Int,Float)->Unit,onExpand:()->Unit,onVisible:(Boolean)->Unit
) {
    val view=LocalView.current
    val update by rememberUpdatedState(onCursor)
    val currentA by rememberUpdatedState(a);val currentB by rememberUpdatedState(b)
    Canvas(Modifier.fillMaxWidth().height(height).background(Color(0xFF090F16)).onGloballyPositioned {p->val bounds=p.boundsInWindow();onVisible(bounds.bottom>0 && bounds.top<view.height)}.clickable(enabled=!cursors,onClickLabel="Розгорнути осцилограф",onClick=onExpand)
        .semantics {contentDescription="Осцилограма: ${Engineering.display(span,"с")} по горизонталі, межі ±${Engineering.display(4*voltsDiv,"В")}. Курсори також керуються повзунками під графіком."}
        .pointerInput(cursors) {
            if(cursors) {
                var active=0
                fun fraction(x:Float)=((x-56.dp.toPx())/(size.width-68.dp.toPx()).coerceAtLeast(1f)).coerceIn(0f,1f)
                detectDragGestures(onDragStart={p->val f=fraction(p.x);active=if(abs(f-currentA)<=abs(f-currentB)) 0 else 1;update(active,f)},onDrag={change,_->change.consume();update(active,fraction(change.position.x))})
            }
        }) {
        val left=56.dp.toPx();val top=22.dp.toPx();val width=(size.width-left-12.dp.toPx()).coerceAtLeast(1f);val h=(size.height-top-28.dp.toPx()).coerceAtLeast(1f)
        fun x(t:Double)=left+(t/span*width).toFloat()
        fun y(v:Double)=top+h*(.5-v/voltsDiv/8).coerceIn(-2.0,3.0).toFloat()
        fun label(text:String,px:Float,py:Float,color:Color=Color(0xFFBEC8D5),align:android.graphics.Paint.Align=android.graphics.Paint.Align.LEFT) {
            val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {this.color=color.toArgb();textSize=10.sp.toPx();textAlign=align}
            drawContext.canvas.nativeCanvas.drawText(text,px,py,paint)
        }
        for(i in 0..10) drawLine(Color.White.copy(alpha=.08f),Offset(left+width*i/10,top),Offset(left+width*i/10,top+h))
        for(i in 0..8) drawLine(Color.White.copy(alpha=if(i==4) .35f else .08f),Offset(left,top+h*i/8),Offset(left+width,top+h*i/8))
        listOf(0,4,8).forEach {i->label(Engineering.display((4-i)*voltsDiv,"В"),left-5.dp.toPx(),top+h*i/8+4.dp.toPx(),align=android.graphics.Paint.Align.RIGHT)}
        listOf(0,5,10).forEach {i->label(Engineering.display(span*i/10,"с"),left+width*i/10,top+h+20.dp.toPx(),align=when(i) {0->android.graphics.Paint.Align.LEFT;10->android.graphics.Paint.Align.RIGHT;else->android.graphics.Paint.Align.CENTER})}
        if(safe) clipRect(left,top,left+width,top+h) {
            visibleChannels.forEach {channel->
                val values=samples.getOrNull(channel).orEmpty();val path=Path();var started=false
                values.forEachIndexed {i,v->if(v.isFinite()) {val px=left+width*i/(values.size-1).coerceAtLeast(1);if(!started) {path.moveTo(px,y(v));started=true} else path.lineTo(px,y(v))} else started=false}
                val color=colours[channel%colours.size]
                drawPath(path,color.copy(alpha=.12f),style=Stroke(6.dp.toPx()))
                drawPath(path,color,style=Stroke(1.8.dp.toPx(),pathEffect=if(channel%2==1) PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(),3.dp.toPx())) else null))
                val index=(sweep*(values.size-1)).toInt().coerceAtLeast(0)
                values.getOrNull(index)?.takeIf {it.isFinite()}?.let {drawCircle(color,3.dp.toPx(),Offset(left+sweep*width,y(it)))}
            }
            drawLine(Color.White.copy(alpha=.25f),Offset(left+sweep*width,top),Offset(left+sweep*width,top+h))
            marker?.takeIf {it in 0.0..span}?.let {drawLine(Color(0xFFFFB366),Offset(x(it),top),Offset(x(it),top+h),2.dp.toPx())}
        }
        if(cursors) listOf(a,b).forEachIndexed {i,f->
            val px=left+width*f;val color=if(i==0) Color(0xFF8CDBD0) else Color(0xFFF5B0D3)
            drawLine(color,Offset(px,top),Offset(px,top+h),1.5.dp.toPx())
            drawCircle(color,5.dp.toPx(),Offset(px,top))
            label(if(i==0) "A" else "B",px,top-8.dp.toPx(),color,android.graphics.Paint.Align.CENTER)
        }
    }
}
