package ua.chyzhevskyi.ohmlette.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ua.chyzhevskyi.ohmlette.Engineering
import ua.chyzhevskyi.ohmlette.calculations.core.Calculation
import kotlin.math.min

/** Draw only topologies represented by the existing calculation modes. Negative hit ids are
 * calculated attenuator parts: they are inspectable, never mapped onto an unrelated input. */
@Composable internal fun InteractiveToolDiagram(
    toolId:String,mode:Int,fields:List<ToolField>,inputs:List<String>,
    calculation:Calculation?,selectedField:Int?,onPick:(Int)->Unit
) {
    if(toolId !in setOf("rc","rlc","attenuator") || mode !in 0..1) return
    val required=when(toolId) {"rc"->5;"rlc"->3;else->2}
    if(fields.size<required || inputs.size<required) return
    val color=MaterialTheme.colorScheme.primary
    val hits=remember {mutableListOf<Pair<Rect,Int>>()}
    var inspected by remember(toolId,mode) {mutableStateOf<Int?>(null)}
    fun value(index:Int)=runCatching {Engineering.display(Engineering.parse(inputs[index]),fields[index].unit)}.getOrElse {inputs[index]+" "+fields[index].unit}
    fun output(index:Int)=calculation?.values?.getOrNull(index)?.let {displayMeasure(it.value,it.unit)}?:"—"
    val title=when(toolId) {
        "rc"->"RC · ${if(mode==0) "напруга через час" else "час до напруги"}"
        "rlc"->if(mode==0) "Послідовна RLC" else "Паралельна RLC"
        else->if(mode==0) "π-атенюатор" else "T-атенюатор"
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(title,style=MaterialTheme.typography.titleMedium)
            Text("Натисніть позначення або кнопку під схемою",style=MaterialTheme.typography.bodySmall)
            Canvas(Modifier.fillMaxWidth().height(220.dp).clipToBounds().semantics {
                contentDescription=title+". Доступне альтернативне керування — кнопки параметрів під схемою."
            }.pointerInput(toolId,mode) {
                detectTapGestures {point->hits.lastOrNull {it.first.contains(point)}?.let {hit->
                    if(hit.second>=0) onPick(hit.second) else inspected=hit.second
                }}
            }) {
                val scale=min(size.width/340f,size.height/210f)
                val dx=(size.width-340f*scale)/2
                val dy=(size.height-210f*scale)/2
                fun at(x:Float,y:Float)=Offset(dx+x*scale,dy+y*scale)
                fun line(x:Float,y:Float,x2:Float,y2:Float)=drawLine(color,at(x,y),at(x2,y2),1.7.dp.toPx())
                fun text(label:String,x:Float,y:Float) {
                    val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        this.color=android.graphics.Color.LTGRAY
                        textSize=min(12.dp.toPx(),12f*scale)
                        textAlign=android.graphics.Paint.Align.CENTER
                    }
                    drawContext.canvas.nativeCanvas.drawText(label,at(x,y).x,at(x,y).y,paint)
                }
                fun hit(x:Float,y:Float,id:Int) {
                    val centre=at(x,y);val half=24.dp.toPx()
                    hits.add(Rect(centre.x-half,centre.y-half,centre.x+half,centre.y+half) to id)
                    if(selectedField==id || (id<0 && inspected==id)) drawCircle(color.copy(alpha=.15f),half,centre)
                }
                fun part(symbol:String,x:Float,y:Float,vertical:Boolean,id:Int,label:String) {
                    hit(x,y,id)
                    if(symbol=="R") {
                        val w=if(vertical) 14f else 34f;val h=if(vertical) 34f else 14f
                        drawRect(color,at(x-w/2,y-h/2),Size(w*scale,h*scale),style=Stroke(1.7.dp.toPx()))
                        if(vertical) {line(x,y-24,x,y-17);line(x,y+17,x,y+24)}
                        else {line(x-24,y,x-17,y);line(x+17,y,x+24,y)}
                    } else if(symbol=="C") {
                        if(vertical) {line(x-13,y-4,x+13,y-4);line(x-13,y+4,x+13,y+4);line(x,y-24,x,y-4);line(x,y+4,x,y+24)}
                        else {line(x-4,y-13,x-4,y+13);line(x+4,y-13,x+4,y+13);line(x-24,y,x-4,y);line(x+4,y,x+24,y)}
                    } else {
                        // Semicircular turns join at their endpoints; leads share the same terminals.
                        for(i in 0..2) {
                            val cx=if(vertical) x else x-14+i*14
                            val cy=if(vertical) y-14+i*14 else y
                            drawArc(color,if(vertical) -90f else 180f,180f,false,
                                at(cx-7,cy-7),Size(14*scale,14*scale),style=Stroke(1.7.dp.toPx()))
                        }
                        if(vertical) {line(x,y-24,x,y-21);line(x,y+21,x,y+24)}
                        else {line(x-24,y,x-21,y);line(x+21,y,x+24,y)}
                    }
                    text(label,x,if(vertical) y+43 else y-24)
                }
                fun node(x:Float,y:Float) {drawCircle(color,3*scale,at(x,y))}
                hits.clear()
                when(toolId) {
                    "rc"->{
                        line(30f,65f,116f,65f);part("R",140f,65f,false,0,"R · "+value(0));line(164f,65f,285f,65f)
                        line(245f,65f,245f,96f);part("C",245f,120f,true,1,"C · "+value(1));line(245f,144f,245f,180f)
                        line(30f,180f,285f,180f);line(30f,65f,30f,101f);line(30f,139f,30f,180f)
                        drawCircle(color,19*scale,at(30f,120f),style=Stroke(1.7.dp.toPx()))
                        text("+",30f,116f);text("−",30f,133f);node(245f,65f)
                        hit(55f,35f,3);text("V∞ · "+value(3),70f,30f)
                        hit(265f,35f,2);text("V₀ · "+value(2),263f,30f)
                        text("V(t)",302f,69f);text("Спільний провід",150f,204f)
                    }
                    "rlc"->{
                        if(mode==0) {
                            line(25f,80f,61f,80f);part("R",85f,80f,false,0,"R · "+value(0))
                            line(109f,80f,146f,80f);part("L",170f,80f,false,1,"L · "+value(1))
                            line(194f,80f,231f,80f);part("C",255f,80f,false,2,"C · "+value(2));line(279f,80f,315f,80f)
                            text("Клема A",40f,145f);text("Клема B",300f,145f)
                        } else {
                            line(25f,55f,315f,55f);line(25f,170f,315f,170f)
                            listOf("R","L","C").forEachIndexed {index,symbol->
                                val x=75f+index*95
                                line(x,55f,x,86f);part(symbol,x,110f,true,index,symbol+" · "+value(index));line(x,134f,x,170f)
                                node(x,55f);node(x,170f)
                            }
                            text("Клема A",35f,34f);text("Клема B",35f,200f)
                        }
                    }
                    "attenuator"->{
                        val pi=mode==0
                        line(15f,60f,if(pi) 146f else 66f,60f)
                        if(pi) {
                            part("R",170f,60f,false,-1,"Rсер · "+output(0));line(194f,60f,325f,60f)
                            listOf(65f,275f).forEach {x->line(x,60f,x,86f);part("R",x,110f,true,-2,"Rш · "+output(1));line(x,134f,x,175f);node(x,60f)}
                        } else {
                            part("R",90f,60f,false,-1,"Rсер · "+output(0));line(114f,60f,226f,60f)
                            part("R",250f,60f,false,-1,"Rсер · "+output(0));line(274f,60f,325f,60f)
                            line(170f,60f,170f,86f);part("R",170f,110f,true,-2,"Rш · "+output(1));line(170f,134f,170f,175f);node(170f,60f)
                        }
                        line(15f,175f,325f,175f)
                        hit(65f,200f,1);hit(275f,200f,1)
                        text("Zвх = "+value(1),65f,204f);text("Zнав = "+value(1),275f,204f)
                        hit(170f,20f,0);text("Ослаблення · "+value(0),170f,18f)
                    }
                }
            }
            val editable=when(toolId) {"rc"->listOf(0,1,2,3,4);"rlc"->listOf(0,1,2);else->listOf(0,1)}
            DetailDisclosure("Список параметрів · альтернативне керування") {
            editable.forEach {index->
                OutlinedButton(onClick={onPick(index)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {
                    Text(fields[index].label+" · "+value(index)+" · Змінити")
                }
            }
            }
            if(toolId=="rc") Text("V∞ — рівень джерела після перемикання; V₀ — початкова напруга C. Вимірюється V(t) на C.",style=MaterialTheme.typography.bodySmall)
            if(toolId=="rlc") Text(if(mode==0) "R, L і C послідовно між клемами A та B; R — послідовні втрати." else "R, L і C паралельно між клемами A та B; R — паралельні втрати.",style=MaterialTheme.typography.bodySmall)
            if(toolId=="attenuator") {
                Text("Показані ідеальні розраховані резистори. Їхні номінали визначаються ослабленням та однаковим опором портів; округлення E24 — у результатах.",style=MaterialTheme.typography.bodySmall)
                inspected?.let {id->Text((if(id==-1) "Послідовний резистор: "+output(0) else "Шунтувальний резистор: "+output(1))+". Змініть ослаблення або опір портів кнопками вище.",style=MaterialTheme.typography.bodyMedium)}
            }
        }
    }
}
