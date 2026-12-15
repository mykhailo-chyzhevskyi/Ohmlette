package ua.chyzhevskyi.ohmlette.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import ua.chyzhevskyi.ohmlette.calculations.components.*
import kotlin.math.*

private data class NetworkBox(val w:Float,val h:Float)
private fun networkBox(n:NetworkNode):NetworkBox = when(n) {
    is NetworkNode.Part->NetworkBox(3f,2f)
    is NetworkNode.Group->{val children=n.children.map(::networkBox);if(children.isEmpty()) NetworkBox(3f,2f) else if(n.connection==Connection.SERIES) NetworkBox(children.sumOf {it.w.toDouble()}.toFloat()+children.size-1,children.maxOf {it.h}) else NetworkBox(children.maxOf {it.w}+2,children.sumOf {it.h.toDouble()}.toFloat()+children.size-1)}
}
@Composable fun NetworkDiagram(root:NetworkNode,capacitors:Boolean,selected:String,onPick:(String)->Unit) {
    fun count(n:NetworkNode):Int=when(n) {is NetworkNode.Part->1;is NetworkNode.Group->n.children.sumOf {count(it)}}
    if(count(root)>128) {Text("Для великої мережі користуйтеся деревом нижче; графічне прев’ю показує до 128 компонентів.",style=MaterialTheme.typography.bodySmall);return}
    var zoom by remember {mutableFloatStateOf(1f)}
    var pan by remember {mutableStateOf(Offset.Zero)}
    var navigating by remember {mutableStateOf(false)}
    val colour=MaterialTheme.colorScheme.primary
    val hits=remember(root) {mutableListOf<Pair<Rect,String>>()}
    OutlinedCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            TextButton(onClick={zoom=(zoom/1.5f).coerceAtLeast(1f)}) {Text("− Масштаб")}
            TextButton(onClick={zoom=(zoom*1.5f).coerceAtMost(12f)}) {Text("+ Масштаб")}
        }
        TextButton(onClick={zoom=1f;pan=Offset.Zero;navigating=false}) {Text("Показати все")}
        FilterChip(navigating,{navigating=!navigating},label={Text(if(navigating) "Переміщення ввімкнено · натисніть для редагування" else "Увімкнути переміщення")},modifier=Modifier.padding(horizontal=12.dp))
        if(navigating) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                listOf("←" to Offset(-64f,0f),"↑" to Offset(0f,-64f),"↓" to Offset(0f,64f),"→" to Offset(64f,0f)).forEach {(label,delta)->
                    TextButton(onClick={pan+=delta},modifier=Modifier.weight(1f).heightIn(min=48.dp)) {Text(label)}
                }
            }
        }
        Canvas(Modifier.semantics {contentDescription="Схема мережі. Компоненти й групи також доступні у списку під схемою."}.fillMaxWidth().height(280.dp).clipToBounds().pointerInput(navigating) {
            if(navigating) detectTransformGestures {_,delta,factor,_->
                zoom=(zoom*factor).coerceIn(1f,12f)
                pan=Offset((pan.x+delta.x).coerceIn(-size.width*6f,size.width*6f),(pan.y+delta.y).coerceIn(-size.height*6f,size.height*6f))
            }
        }.pointerInput(root,onPick,navigating) {detectTapGestures {point->if(!navigating) hits.lastOrNull {it.first.contains(point)}?.let {onPick(it.second)}}}) {
            val box=networkBox(root);val scale=min((size.width-24.dp.toPx())/box.w,(size.height-24.dp.toPx())/box.h)*zoom
            val dx=(size.width-box.w*scale)/2+pan.x;val dy=(size.height-box.h*scale)/2+pan.y
            fun at(x:Float,y:Float)=Offset(dx+x*scale,dy+y*scale)
            fun wire(x:Float,y:Float,x2:Float,y2:Float)=drawLine(colour,at(x,y),at(x2,y2),1.5.dp.toPx())
            hits.clear();var number=0
            fun draw(n:NetworkNode,x:Float,y:Float,path:List<Int>) {
                val b=networkBox(n);val mid=y+b.h/2
                when(n) {
                    is NetworkNode.Part->{
                        number++;val key=path.joinToString("/");val centre=at(x+1.5f,mid)
                        if(key==selected) drawRect(colour.copy(alpha=.15f),at(x,y),Size(b.w*scale,b.h*scale))
                        wire(x,mid,x+.8f,mid);wire(x+2.2f,mid,x+3,mid)
                        if(capacitors) {wire(x+1.25f,mid-.45f,x+1.25f,mid+.45f);wire(x+1.75f,mid-.45f,x+1.75f,mid+.45f);wire(x+.8f,mid,x+1.25f,mid);wire(x+1.75f,mid,x+2.2f,mid)}
                        else drawRect(colour,at(x+.8f,mid-.35f),Size(1.4f*scale,.7f*scale),style=Stroke(1.5.dp.toPx()))
                        val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {color=android.graphics.Color.LTGRAY;textSize=min(11.dp.toPx(),scale*.45f).coerceAtLeast(8f);textAlign=android.graphics.Paint.Align.CENTER}
                        drawContext.canvas.nativeCanvas.drawText((if(capacitors) "C" else "R")+number+" · "+n.text,centre.x,at(x,mid+.85f).y,paint)
                        hits.add(Rect(at(x,y),at(x+b.w,y+b.h)) to key)
                    }
                    is NetworkNode.Group->{
                        val key=path.joinToString("/")
                        hits.add(Rect(at(x,y),at(x+b.w,y+b.h)) to key)
                        if(key==selected) {
                            drawRect(colour.copy(alpha=.07f),at(x,y),Size(b.w*scale,b.h*scale))
                            drawRect(colour,at(x,y),Size(b.w*scale,b.h*scale),style=Stroke(2.dp.toPx()))
                        }
                        if(n.children.isEmpty()) {wire(x,mid,x+b.w,mid);return}
                        if(n.connection==Connection.SERIES) {
                            var cursor=x
                            n.children.forEachIndexed {i,child->val c=networkBox(child);draw(child,cursor,y+(b.h-c.h)/2,path+i);cursor+=c.w;if(i<n.children.lastIndex) {wire(cursor,mid,cursor+1,mid);cursor++}}
                        } else {
                            var cursor=y;val centres=mutableListOf<Float>()
                            n.children.forEachIndexed {i,child->val c=networkBox(child);val childX=x+1+(b.w-2-c.w)/2;val cy=cursor+c.h/2;centres.add(cy);wire(x+.5f,cy,childX,cy);draw(child,childX,cursor,path+i);wire(childX+c.w,cy,x+b.w-.5f,cy);cursor+=c.h+1}
                            wire(x+.5f,centres.first(),x+.5f,centres.last());wire(x+b.w-.5f,centres.first(),x+b.w-.5f,centres.last());wire(x,mid,x+.5f,mid);wire(x+b.w-.5f,mid,x+b.w,mid)
                        }
                    }
                }
            }
            draw(root,0f,0f,emptyList())
        }
        Text("Торкніться компонента або вільної ділянки групи. Для точного вибору є список нижче.",Modifier.padding(12.dp),style=MaterialTheme.typography.bodySmall)
    }
}
