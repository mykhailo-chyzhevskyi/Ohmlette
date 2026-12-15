package ua.chyzhevskyi.ohmlette.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import ua.chyzhevskyi.ohmlette.*
import ua.chyzhevskyi.ohmlette.calculations.signals.SignalMath
import kotlin.math.*

@Composable fun FilterScreen() {
    var rl by rememberSaveable {mutableStateOf(false)}
    var high by rememberSaveable {mutableStateOf(false)}
    var solve by rememberSaveable {mutableIntStateOf(0)}
    var r by rememberSaveable {mutableStateOf("10k")}
    var c by rememberSaveable {mutableStateOf("100n")}
    var l by rememberSaveable {mutableStateOf("10m")}
    var f by rememberSaveable {mutableStateOf("1k")}
    var phase by rememberSaveable {mutableStateOf(false)}
    var target by rememberSaveable {mutableStateOf("")}
    var editing by rememberSaveable {mutableStateOf(false)}
    if(editing) CircuitValueEditor(
        title="$target — ${when(target) {"R"->"опір";"L"->"індуктивність";else->"ємність"}}",
        value=when(target) {"R"->r;"L"->l;else->c},
        unit=when(target) {"R"->"Ом";"L"->"Гн";else->"Ф"},
        onValue={when(target) {"R"->r=it;"L"->l=it;else->c=it}},
        onDismiss={editing=false}
    )
    val result=runCatching {SignalMath.filter(if(solve==1) 1.0 else Engineering.parse(r),if(solve==2) 1.0 else Engineering.parse(if(rl) l else c),if(solve==0) 1.0 else Engineering.parse(f),solve,rl,high)}
    val diagramR=if(solve==1) result.getOrNull()?.values?.getOrNull(1)?.value?.toString()?:"—" else r
    val diagramReactive=if(solve==2) result.getOrNull()?.values?.getOrNull(2)?.value?.toString()?:"—" else if(rl) l else c
    FilterDiagram(rl,high,diagramR,diagramReactive,target) {id->
        target=id
        if((id=="R" && solve==1) || (id!="R" && solve==2)) {
            runCatching {SignalMath.filter(if(solve==1) 1.0 else Engineering.parse(r),if(solve==2) 1.0 else Engineering.parse(if(rl) l else c),Engineering.parse(f),solve,rl,high)}.onSuccess {base->
                val nominal=base.values[if(solve==1) 1 else 2].value.toString()
                if(id=="R") r=nominal else if(rl) l=nominal else c=nominal
            }
            solve=0
        }
        editing=true
    }
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {FilterChip(!rl,{rl=false;target="";editing=false},label={Text("RC")},modifier=Modifier.heightIn(min=48.dp));FilterChip(rl,{rl=true;target="";editing=false},label={Text("RL")},modifier=Modifier.heightIn(min=48.dp));FilterChip(!high,{high=false},label={Text("НЧ")},modifier=Modifier.heightIn(min=48.dp));FilterChip(high,{high=true},label={Text("ВЧ")},modifier=Modifier.heightIn(min=48.dp))}
    result.onSuccess {base->
        ResultSummary(base)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {FilterChip(!phase,{phase=false},label={Text("АЧХ")});FilterChip(phase,{phase=true},label={Text("Фаза")})}
        val fc=base.values[0].value
        var previewFrequency by rememberSaveable {mutableStateOf("1k")}
        var previewAmplitude by rememberSaveable {mutableStateOf("5")}
        val scope=remember(previewFrequency,previewAmplitude,fc,high) {runCatching {
            ua.chyzhevskyi.ohmlette.calculations.signals.ScopeMath.filter(Engineering.parse(previewFrequency),fc,Engineering.parse(previewAmplitude),high)
        }}
        scope.onSuccess {AnimatedScope(it)}.onFailure {Text(it.message?:"Перевірте сигнал",color=MaterialTheme.colorScheme.error)}
        val shown=if(phase) base.copy(plot=base.plot?.copy(title="Фазова характеристика",yUnit="°",points=base.plot.points.map {(x,_)->x to ((if(high) 90.0 else 0.0)-atan(x/fc)*180/PI)})) else base
        DetailDisclosure("Вхідний сигнал") {
        NumberInput(ToolField("Частота вхідного синуса","Гц","1k"),previewFrequency,{previewFrequency=it})
        NumberInput(ToolField("Амплітуда вхідного синуса","В","5"),previewAmplitude,{previewAmplitude=it})
        }
        DetailDisclosure("Схема, АЧХ і пояснення") {
            ResultPanel("Пасивний фільтр",shown)
        }
        var series by rememberSaveable {mutableStateOf("E24")}
        TouchPicker("Ряд для округлення",listOf("E12" to "12 значень","E24" to "24 значення","E96" to "96 значень"),series,{series=it},Modifier.fillMaxWidth())
        val index=if(solve==1) 1 else 2;val component=base.values[index]
        runCatching {
            val nearest=Engineering.nearest(component.value,series.drop(1).toInt()).first()
            val actual=if(index==1) SignalMath.filter(nearest.resistance,base.values[2].value,1.0,0,rl,high) else SignalMath.filter(base.values[1].value,nearest.resistance,1.0,0,rl,high)
            nearest to actual
        }.onSuccess {(nearest,actual)->
            MetricTile("Після округлення ${component.label}",Engineering.display(nearest.resistance,component.unit),accent=false)
            MetricTile("Фактична частота зрізу",Engineering.display(actual.values[0].value,"Гц"),accent=false)
        }.onFailure {Text("Округлення недоступне: ${it.message}",color=MaterialTheme.colorScheme.error)}
    }.onFailure {Text(it.message?:"Перевірте значення",color=MaterialTheme.colorScheme.error)}
        Text("Параметри фільтра",style=MaterialTheme.typography.titleSmall)
    TouchPicker("Знайти параметр",listOf("Частоту зрізу" to "За двома компонентами","Опір R" to "За частотою та C/L",(if(rl) "Індуктивність L" else "Ємність C") to "За частотою та R"),when(solve) {0->"Частоту зрізу";1->"Опір R";else->if(rl) "Індуктивність L" else "Ємність C"},{solve=when(it) {"Частоту зрізу"->0;"Опір R"->1;else->2}},Modifier.fillMaxWidth())
    if(solve!=1) EngInput("Опір R",r,"Ом",{r=it})
    if(solve!=2) {if(rl) EngInput("Індуктивність L",l,"Гн",{l=it}) else EngInput("Ємність C",c,"Ф",{c=it})}
    if(solve!=0) EngInput("Частота зрізу",f,"Гц",{f=it})

}
@Composable fun FilterDiagram(rl:Boolean,high:Boolean,r:String="",reactiveValue:String="",selected:String="",onPick:((String)->Unit)?=null) {
    val color=MaterialTheme.colorScheme.primary
    OutlinedCard(Modifier.fillMaxWidth()) {Column(Modifier.padding(14.dp)) {
        Text("Натисніть компонент або його кнопку під схемою",style=MaterialTheme.typography.bodySmall)
        Text("${if(rl) "RL" else "RC"} · ${if(high) "високі" else "низькі"} частоти",style=MaterialTheme.typography.titleMedium)
        val reactive=if(rl) "L" else "C"
        val reactiveSeries=if(rl) !high else high
        val series=if(reactiveSeries) reactive else "R"
        val shunt=if(reactiveSeries) "R" else reactive
        fun componentValue(id:String):String {
            val text=if(id=="R") r else reactiveValue
            val unit=if(id=="R") "Ом" else if(rl) "Гн" else "Ф"
            return runCatching {Engineering.display(Engineering.parse(text),unit)}.getOrElse {"$text $unit"}
        }
        Canvas(Modifier.semantics {contentDescription="Схема фільтра. Вхід ліворуч, вихід праворуч, нижня лінія — спільний провід. Для редагування використайте кнопки компонентів під схемою."}.fillMaxWidth().height(170.dp).pointerInput(rl,high,onPick) {
            detectTapGestures {point->
                val scale=size.width/300f
                val a=Offset(84*scale,30*scale)
                val b=Offset(210*scale,65*scale)
                if(onPick!=null) onPick(if((point-a).getDistance()<(point-b).getDistance()) series else shunt)
            }
        }) {
            val s=size.width/300
            if(selected.isNotEmpty()) {
                val point=if(selected==series) Offset(84*s,30*s) else Offset(210*s,65*s)
                drawCircle(color.copy(alpha=.18f),25*s,point)
                drawCircle(color,25*s,point,style=Stroke(2.dp.toPx()))
            }
            fun line(x:Float,y:Float,x2:Float,y2:Float)=drawLine(color,Offset(x*s,y*s),Offset(x2*s,y2*s),2.dp.toPx())
            fun component(id:String,x:Float,y:Float,vertical:Boolean=false) {
                if(id=="R") {if(vertical) {drawRect(color,Offset((x-7)*s,(y-15)*s),Size(14*s,30*s),style=Stroke(2.dp.toPx()));line(x,y-20,x,y-15);line(x,y+15,x,y+20)} else drawRect(color,Offset((x-20)*s,(y-7)*s),Size(40*s,14*s),style=Stroke(2.dp.toPx()))}
                else if(id=="C") {if(vertical) {line(x-14,y-4,x+14,y-4);line(x-14,y+4,x+14,y+4);line(x,y-20,x,y-4);line(x,y+4,x,y+20)} else {line(x-4,y-14,x-4,y+14);line(x+4,y-14,x+4,y+14);line(x-20,y,x-4,y);line(x+4,y,x+20,y)}}
                else {for(i in 0..2) drawCircle(color,7*s,Offset((if(vertical) x else x-14+i*14)*s,(if(vertical) y-14+i*14 else y)*s),style=Stroke(1.5.dp.toPx()))}
            }
            val reactive=if(rl) "L" else "C";val reactiveSeries=if(rl) !high else high
            line(8f,30f,64f,30f);component(if(reactiveSeries) reactive else "R",84f,30f);line(104f,30f,278f,30f)
            line(210f,30f,210f,45f);component(if(reactiveSeries) "R" else reactive,210f,65f,true);line(210f,85f,210f,100f)
            line(8f,100f,280f,100f);drawCircle(color,4*s,Offset(210*s,30*s))
            val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                this.color=android.graphics.Color.LTGRAY;textSize=12.dp.toPx();textAlign=android.graphics.Paint.Align.CENTER
            }
            fun label(id:String)=id+" · "+componentValue(id)
            drawContext.canvas.nativeCanvas.drawText(label(series),84*s,10*s,paint)
            paint.textAlign=android.graphics.Paint.Align.LEFT
            drawContext.canvas.nativeCanvas.drawText(label(shunt),160*s,145*s,paint)
            paint.textAlign=android.graphics.Paint.Align.CENTER
            drawContext.canvas.nativeCanvas.drawText("Вхід",25*s,125*s,paint)
            drawContext.canvas.nativeCanvas.drawText("Вихід",265*s,125*s,paint)
        }
        if(onPick!=null) Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf(series,shunt).forEach {id->
                FilterChip(selected==id,{onPick(id)},label={Text("$id · ${componentValue(id)} · Змінити")},modifier=Modifier.heightIn(min=48.dp).weight(1f))
            }
        }
        Text("Вхід ліворуч · вихід праворуч · нижня лінія — спільний провід",style=MaterialTheme.typography.bodySmall)
    }}
}
