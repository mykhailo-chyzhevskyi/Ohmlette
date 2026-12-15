package ua.chyzhevskyi.ohmlette.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ua.chyzhevskyi.ohmlette.*
import ua.chyzhevskyi.ohmlette.calculations.core.*
import kotlin.math.*

fun displayMeasure(value:Double,unit:String)=if(unit in setOf("Ом","Ф","Гн","В","А","Гц","с","м","Вт","Дж")) Engineering.display(value,unit) else java.math.BigDecimal.valueOf(value).round(java.math.MathContext(6)).stripTrailingZeros().toPlainString().replace('.',',')+if(unit.isBlank()) "" else " $unit"
fun copyText(context:Context,text:String) {(context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Ohmlette",text))}

@Composable fun NumberInput(field:ToolField,value:String,change:(String)->Unit,modifier:Modifier=Modifier,next:Boolean=false) {
    val focus=androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard=androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    if(field.unit in setOf("Ом","Ф","Гн","В","А","Гц","с","м","Вт")) EngInput(field.label,value,field.unit,change,modifier,next=next)
    else OutlinedTextField(value,change,label={Text(field.label)},suffix={Text(field.unit)},modifier=modifier.fillMaxWidth(),singleLine=true,
        isError=value.isNotBlank() && runCatching {Engineering.parse(value)}.isFailure,
        supportingText={if(value.isNotBlank() && runCatching {Engineering.parse(value)}.isFailure) Text("Перевірте число або вираз")},
        keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Ascii,imeAction=if(next) androidx.compose.ui.text.input.ImeAction.Next else androidx.compose.ui.text.input.ImeAction.Done),
        keyboardActions=androidx.compose.foundation.text.KeyboardActions(onNext={focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Next)},onDone={focus.clearFocus();keyboard?.hide()}))
}
@Composable fun ResultPanel(title:String,result:Calculation,details:String="") {
    val context=LocalContext.current
    var copied by remember(result) {mutableStateOf(false)}
    result.values.forEachIndexed {i,m->MetricTile(m.label,displayMeasure(m.value,m.unit),accent=i==0)}
    result.plot?.let {PlotPreview(it)}
    result.notes.forEach {Text(it,style=MaterialTheme.typography.bodySmall)}
    OutlinedButton(onClick={copyText(context,title+"\n"+details+"\n"+result.values.joinToString("\n") {it.label+": "+displayMeasure(it.value,it.unit)});copied=true},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text(if(copied) "Скопійовано" else "Копіювати результат")}
}
@Composable fun PlotPreview(plot:Plot) {
    val points=plot.points.filter {it.first.isFinite() && it.second.isFinite() && (!plot.logX || it.first>0)}
    if(points.size<2) return
    val primary=MaterialTheme.colorScheme.primary
    OutlinedCard(Modifier.fillMaxWidth()) {Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(plot.title,style=MaterialTheme.typography.titleMedium)
        val xs=points.map {if(plot.logX) log10(it.first) else it.first};val ys=points.map {it.second}
        val xmin=xs.min();val xmax=xs.max();val ymin=ys.min();val ymax=ys.max();val span=(ymax-ymin).coerceAtLeast(1e-12)
        Canvas(Modifier.fillMaxWidth().height(170.dp)) {
            for(i in 0..8) drawLine(Color.White.copy(alpha=.08f),Offset(size.width*i/8,0f),Offset(size.width*i/8,size.height))
            for(i in 0..4) drawLine(Color.White.copy(alpha=.08f),Offset(0f,size.height*i/4),Offset(size.width,size.height*i/4))
            val path=Path();points.indices.forEach {i->val x=((xs[i]-xmin)/(xmax-xmin).coerceAtLeast(1e-30)*size.width).toFloat();val y=((.95-.9*(ys[i]-ymin)/span)*size.height).toFloat();if(i==0) path.moveTo(x,y) else path.lineTo(x,y)}
            drawPath(path,primary,style=Stroke(2.dp.toPx()))
        }
        Text("X: ${displayMeasure(points.first().first,plot.xUnit)} → ${displayMeasure(points.last().first,plot.xUnit)}${if(plot.logX) " · log" else ""}\nY: ${displayMeasure(ymin,plot.yUnit)} → ${displayMeasure(ymax,plot.yUnit)}",style=MaterialTheme.typography.bodySmall)
    }}
}
@Composable fun FormToolScreen(tool:WorkbenchTool) {
    var mode by rememberSaveable(tool.id) {mutableIntStateOf(0)}
    val selected=tool.modes[mode]
    var inputs by rememberSaveable(tool.id,mode) {mutableStateOf(selected.fields.map {it.initial})}
    var previewFrequency by rememberSaveable(tool.id) {mutableStateOf("1k")}
    val values=runCatching {inputs.map {Engineering.parse(it)}}
    val result=values.mapCatching {selected.calculate(it)}
    var circuitField by rememberSaveable(tool.id,mode) {mutableStateOf<Int?>(null)}
    val circuitSupported=tool.id in setOf("rc","rlc","attenuator") && mode in 0..1
    val animated=tool.id in setOf("period","waveform","pwm-rc","rc")
    val fields=if(tool.id=="waveform") selected.fields+ToolField("Частота сигналу","Гц","1k") else selected.fields
    val shownInputs=if(tool.id=="waveform") inputs+previewFrequency else inputs
    val changeInput:(Int,String)->Unit={i,new->if(i==selected.fields.size) previewFrequency=new else inputs=inputs.toMutableList().also {it[i]=new}}
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        if(tool.modes.size>1) TouchPicker("Режим розрахунку",tool.modes.map {it.title to it.title},selected.title,{title->mode=tool.modes.indexOfFirst {it.title==title}},Modifier.fillMaxWidth())
        if(circuitSupported) InteractiveToolDiagram(tool.id,mode,selected.fields,inputs,result.getOrNull(),circuitField) {index->circuitField=index}
        circuitField?.takeIf {it in selected.fields.indices}?.let {index->
            val field=selected.fields[index]
            AlertDialog(onDismissRequest={circuitField=null},title={Text(field.label)},text={
                Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    NumberInput(field,inputs[index],{text->changeInput(index,text)})
                    Text("Зміни одразу застосовуються до схеми й розрахунку.",style=MaterialTheme.typography.bodySmall)
                    result.onSuccess {calculation->calculation.values.firstOrNull()?.let {measure->
                        Text(measure.label+": "+displayMeasure(measure.value,measure.unit),style=MaterialTheme.typography.titleMedium)
                    }}.onFailure {Text(it.message?:"Перевірте введення",color=MaterialTheme.colorScheme.error)}
                }
            },confirmButton={TextButton(onClick={circuitField=null}) {Text("До схеми")}})
        }
        if(animated && result.isFailure) SignalParameterEditor(fields,shownInputs,changeInput)
        result.onSuccess {calculation->
            if(animated) ToolScope(tool.id,mode,values.getOrThrow(),previewFrequency,parameterControls={SignalParameterEditor(fields,shownInputs,changeInput)},measurementControls={ResultSummary(calculation,shortLabels=tool.id=="waveform")})
            if(!animated) ResultSummary(calculation,shortLabels=tool.id=="waveform")
            if(!animated) calculation.plot?.let {PlotPreview(it)}
        }.onFailure {Text(it.message?:"Перевірте введення",color=MaterialTheme.colorScheme.error)}
        if(!animated) {
            Text("Параметри",style=MaterialTheme.typography.titleSmall)
            ParameterGrid(fields,shownInputs,changeInput)
        }
        var resetRequested by remember {mutableStateOf(false)}
        TextButton(onClick={resetRequested=true},modifier=Modifier.heightIn(min=48.dp)) {Text("Початкові значення") }
        if(resetRequested) AlertDialog(onDismissRequest={resetRequested=false},title={Text("Відновити початкові значення?")},text={Text("Поточні параметри цього режиму буде замінено.")},confirmButton={TextButton(onClick={inputs=selected.fields.map {it.initial};previewFrequency="1k";resetRequested=false}) {Text("Відновити")}},dismissButton={TextButton(onClick={resetRequested=false}) {Text("Скасувати")}})
        val shortFormula=when(tool.id) {
            "period" -> "T = 1/f · φ = 360°·f·Δt"
            "waveform" -> when(mode) {0->"RMS = √(DC² + A²/2)";1->"RMS = √(DC² + A²)";2->"RMS = √(DC² + A²/3)";else->"RMS = √(DC² + D·(A² + 2·DC·A)) · D = заповнення/100"}
            "pwm-rc" -> "Vсередня = Vнижня + (Vверхня − Vнижня)·D/100 · τ = RC"
            "rc" -> "V(t) = V∞ + (V₀ − V∞)·exp(−t/RC)"
            else -> null
        }
        shortFormula?.let {Text(it,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.primary)}
        DetailDisclosure("Формули й пояснення") {
            Text("Поля приймають вирази: 4k7, 10k+330. Для режиму формули натисніть ƒx у полі.",style=MaterialTheme.typography.bodySmall)
            result.onSuccess {r->r.notes.forEach {Text(it,style=MaterialTheme.typography.bodySmall)}}
            if(tool.id=="waveform") Text("Частота задає вигляд осцилограми; RMS ідеального сигналу від неї не залежить.",style=MaterialTheme.typography.bodySmall)
        }
        val context=LocalContext.current
        var copied by remember(shownInputs,mode) {mutableStateOf(false)}
        OutlinedButton(onClick={result.onSuccess {r->copyText(context,tool.title+"\nРежим: "+selected.title+"\n"+fields.indices.joinToString("\n") {i->fields[i].label+": "+shownInputs[i]+" "+fields[i].unit}+"\n"+r.values.joinToString("\n"){it.label+": "+displayMeasure(it.value,it.unit)});copied=true}},enabled=result.isSuccess,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text(if(copied) "Скопійовано" else "Копіювати результат")}
    }
}
