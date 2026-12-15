package ua.chyzhevskyi.ohmlette.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.MotionDurationScale
import kotlin.coroutines.coroutineContext
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import ua.chyzhevskyi.ohmlette.*
import ua.chyzhevskyi.ohmlette.calculations.signals.*
import kotlin.math.*

@OptIn(ExperimentalLayoutApi::class,ExperimentalMaterial3Api::class)
@Composable fun AnimatedScope(frame:ScopeFrame,parameterControls:(@Composable ()->Unit)?=null,measurementControls:(@Composable ()->Unit)?=null) {
    if(frame.channels.isEmpty()) {Text("Немає каналів для перегляду");return}
    var cursorMode by rememberSaveable {mutableStateOf(false)}
    var cursorA by rememberSaveable {mutableFloatStateOf(.25f)}
    var cursorB by rememberSaveable {mutableFloatStateOf(.75f)}
    var cursorChannel by rememberSaveable {mutableIntStateOf(0)}
    var hiddenMask by rememberSaveable {mutableIntStateOf(0)}
    var cursorAdjust by rememberSaveable {mutableStateOf(false)}
    var expanded by rememberSaveable {mutableStateOf(false)}
    var running by rememberSaveable {mutableStateOf(true)}
    var timeDiv by rememberSaveable {mutableDoubleStateOf(frame.span/10)}
    var manualVoltsDiv by rememberSaveable {mutableDoubleStateOf(1.0)}
    var autoVertical by rememberSaveable {mutableStateOf(true)}
    val voltsDiv=if(autoVertical) frame.extent/3.2 else manualVoltsDiv
    var sweep by remember {mutableFloatStateOf(0f)}
    var visible by remember {mutableStateOf(false)}
    val owner=LocalLifecycleOwner.current
    var resumed by remember {mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
    DisposableEffect(owner) {
        val observer=LifecycleEventObserver {_,_->resumed=owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)}
        owner.lifecycle.addObserver(observer);onDispose {owner.lifecycle.removeObserver(observer)}
    }
    LaunchedEffect(frame) {sweep=0f}
    LaunchedEffect(running,visible,resumed,expanded) {
        val durationScale=coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if(running && (visible || expanded) && resumed && durationScale>0f) {
            var last=0L
            while(isActive) {withFrameNanos {now->if(last!=0L) sweep=(sweep+(now-last).coerceAtMost(100_000_000)/6_000_000_000f)%1f;last=now};delay(32)}
        }
    }
    var controls by rememberSaveable {mutableStateOf(false)}
    var panel by rememberSaveable {mutableStateOf<String?>(null)}
    val view=LocalView.current
    val colours=listOf(MaterialTheme.colorScheme.primary,Color(0xFF8CA9EC))
    OutlinedCard(Modifier.fillMaxWidth()) {Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Text("Осцилограф",style=MaterialTheme.typography.titleSmall)
        FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            TextButton(onClick={expanded=false;panel="Шкали"},modifier=Modifier.heightIn(min=48.dp)) {Text("Шкали") }
            TextButton(onClick={running=!running},modifier=Modifier.heightIn(min=48.dp)) {Text(if(running) "Ⅱ Пауза" else "▶ Пуск")}
        }
        val channelControls: @Composable ()->Unit = {
            if(frame.channels.size==1) Text(frame.channels[0].label,color=colours[0],style=MaterialTheme.typography.labelSmall)
            else FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                frame.channels.forEachIndexed {i,ch->
                    val selectedForCursor=cursorMode && i==cursorChannel.coerceIn(frame.channels.indices)
                    val shown=hiddenMask and (1 shl i)==0 || selectedForCursor
                    FilterChip(shown,{if(!selectedForCursor) hiddenMask=hiddenMask xor (1 shl i)},label={Text("${ch.label} · ${if(shown) "видно" else "сховано"}",color=colours[i%colours.size])},modifier=Modifier.heightIn(min=48.dp))
                }
            }
            if(cursorMode) Text("Канал вимірювання залишається видимим. Для приховування виберіть інший канал курсорів.",style=MaterialTheme.typography.bodySmall)
        }
        channelControls()
        val span=timeDiv*10
        val tooDense=frame.frequency?.let {!(it*span).isFinite() || it*span>24} ?: false
        val safe=span.isFinite() && span>0 && voltsDiv.isFinite() && voltsDiv>0 && !tooDense
        // Sample at most 2 channels × 601 points when inputs/scale change, never every frame.
        val samples=remember(frame,span,safe) {if(safe) frame.channels.map {ch->(0..600).map {ch.sample(span*it/600)}} else emptyList()}
        val clippedChannels=remember(samples,voltsDiv,hiddenMask,cursorMode,cursorChannel) {
            samples.indices.filter {channel->(hiddenMask and (1 shl channel)==0 || (cursorMode && channel==cursorChannel)) && samples[channel].any {it.isFinite() && abs(it)>4*voltsDiv}}
        }
        val visibleChannels=frame.channels.indices.filter {hiddenMask and (1 shl it)==0 || (cursorMode && it==cursorChannel.coerceIn(frame.channels.indices))}
        val graph: @Composable (Dp)->Unit = {height->
            ScopeViewport(samples,visibleChannels,colours,span,voltsDiv,height,sweep,safe,frame.marker,cursorMode,cursorA,cursorB,
                onCursor={which,fraction->if(which==0) cursorA=fraction else cursorB=fraction},onExpand={expanded=true},onVisible={visible=it})
        }
        val cursorControls: @Composable ()->Unit = {
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                FilterChip(cursorMode,{cursorMode=!cursorMode},label={Text("Курсори A/B")},modifier=Modifier.heightIn(min=48.dp))
                frame.channels.forEachIndexed {i,ch->
                    if(cursorMode) FilterChip(cursorChannel==i,{cursorChannel=i;hiddenMask=hiddenMask and (1 shl i).inv()},label={Text("Вимір: ${ch.label}")},modifier=Modifier.heightIn(min=48.dp))
                }
            }
            if(cursorMode) {
                val ta=ScopeScale.cursorTime(cursorA,span);val tb=ScopeScale.cursorTime(cursorB,span)
                val channel=frame.channels[cursorChannel.coerceIn(frame.channels.indices)]
                val va=channel.sample(ta);val vb=channel.sample(tb)
                Text("A ${Engineering.display(ta,"с")} · B ${Engineering.display(tb,"с")} · Δt ${Engineering.display(abs(tb-ta),"с")}",style=MaterialTheme.typography.bodySmall)
                val reciprocal=ScopeScale.reciprocalDelta(ta,tb)?.let {Engineering.display(it,"Гц")} ?: "— (A = B)"
                Text("1/Δt $reciprocal · ${channel.label}",style=MaterialTheme.typography.bodySmall)
                Text(if(va.isFinite() && vb.isFinite() && (vb-va).isFinite()) "VA ${Engineering.display(va,"В")} · VB ${Engineering.display(vb,"В")} · ΔV(B−A) ${Engineering.display(vb-va,"В")}" else "Значення каналу в точці курсора недоступне",style=MaterialTheme.typography.bodySmall)
                Text("Перетягніть A/B на графіку. 1/Δt — обернений інтервал, а не автоматично частота сигналу.",style=MaterialTheme.typography.bodySmall)
                TextButton(onClick={cursorAdjust=!cursorAdjust},modifier=Modifier.heightIn(min=48.dp)) {Text(if(cursorAdjust) "Сховати повзунки курсорів" else "Налаштувати курсори повзунками")}
                if(cursorAdjust) {
                Text("Курсор A",style=MaterialTheme.typography.labelSmall)
                Slider(cursorA,{cursorA=it},modifier=Modifier.semantics {contentDescription="Час курсора A"})
                Text("Курсор B",style=MaterialTheme.typography.labelSmall)
                Slider(cursorB,{cursorB=it},modifier=Modifier.semantics {contentDescription="Час курсора B"})
                }
            }
        }
        graph(220.dp)
        measurementControls?.invoke()
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick={panel="Сигнал"},modifier=Modifier.weight(1f).heightIn(min=56.dp)) {Text("Сигнал") }
            OutlinedButton(onClick={cursorMode=true;panel="Курсори"},modifier=Modifier.weight(1f).heightIn(min=56.dp)) {Text("Курсори") }
        }
        TextButton(onClick={expanded=true},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Розгорнути осцилограф")}
        Text("${Engineering.display(timeDiv,"с")}/под · ${Engineering.display(voltsDiv,"В")}/под · ${if(autoVertical) "Авто" else "Вручну"} · 0 В по центру",style=MaterialTheme.typography.bodySmall)

        if(clippedChannels.isNotEmpty()) Text(
            "Обрізано: ${clippedChannels.joinToString {frame.channels[it].label}} · межі ±${Engineering.display(4*voltsDiv,"В")}. Збільште В/под або виберіть «Авто» в шкалах.",
            color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall
        )
        if(tooDense) Text("Забагато періодів для цієї шкали. Натисніть «Авто» або зменште час на поділку.",color=MaterialTheme.colorScheme.error)
        TextButton(onClick={expanded=false;panel="Шкали"},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text(if(controls) "Згорнути налаштування шкал ▴" else "Масштаб і розгортка ▾")}
        val scaleControls: @Composable ()->Unit = {
        Text("Шкали 1–2–5 · с/под і В/под",style=MaterialTheme.typography.labelMedium)
        FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick={timeDiv=ScopeScale.step(timeDiv,false).coerceAtLeast(1e-15)},modifier=Modifier.widthIn(min=96.dp).heightIn(min=48.dp),contentPadding=PaddingValues(4.dp)) {Text("Час −")}
            OutlinedButton(onClick={timeDiv=frame.span/10;autoVertical=true;sweep=0f},modifier=Modifier.widthIn(min=96.dp).heightIn(min=48.dp),contentPadding=PaddingValues(4.dp)) {Text("Авто")}
            OutlinedButton(onClick={timeDiv=ScopeScale.step(timeDiv,true).coerceAtMost(1e12)},modifier=Modifier.widthIn(min=96.dp).heightIn(min=48.dp),contentPadding=PaddingValues(4.dp)) {Text("Час +")}
        }
        FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick={manualVoltsDiv=ScopeScale.step(voltsDiv,false).coerceAtLeast(1e-15);autoVertical=false},modifier=Modifier.widthIn(min=96.dp).heightIn(min=48.dp)) {Text("В/под −")}
            OutlinedButton(onClick={manualVoltsDiv=ScopeScale.step(voltsDiv,true).coerceAtMost(1e15);autoVertical=false},modifier=Modifier.widthIn(min=96.dp).heightIn(min=48.dp)) {Text("В/под +")}
        }
        Text("Повільна розгортка для перегляду, не реальний час. Авто підлаштовує висоту при зміні сигналу. Кнопки В/под вмикають ручний масштаб. За межами шкали сигнал обрізається.",style=MaterialTheme.typography.bodySmall)
        if(frame.marker!=null) Text("Помаранчева лінія — заданий / розрахований час.",style=MaterialTheme.typography.bodySmall)
        }

        if(panel!=null) ModalBottomSheet(onDismissRequest={panel=null},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(panel!!,style=MaterialTheme.typography.titleLarge)
                when(panel) {"Сигнал"->parameterControls?.invoke();"Курсори"->cursorControls();else->scaleControls()}
                Button(onClick={panel=null},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)) {Text("До графіка") }
            }
        }
        if(expanded) Dialog(onDismissRequest={expanded=false},properties=DialogProperties(usePlatformDefaultWidth=false)) {
            Surface(Modifier.fillMaxWidth().padding(12.dp),shape=MaterialTheme.shapes.large) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {Text("Осцилограф",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium);TextButton(onClick={expanded=false},modifier=Modifier.heightIn(min=48.dp)) {Text("Закрити")}}
                    channelControls()
                    graph(320.dp)
                    measurementControls?.invoke()
                    cursorControls()
                    Text("${Engineering.display(timeDiv,"с")}/под · ${Engineering.display(voltsDiv,"В")}/под",style=MaterialTheme.typography.bodySmall)
                    if(clippedChannels.isNotEmpty()) Text("Сигнал обрізано по висоті. Збільште В/под або натисніть «Авто».",color=MaterialTheme.colorScheme.error)
                    if(tooDense) Text("Забагато періодів. Зменште час на поділку або натисніть «Авто».",color=MaterialTheme.colorScheme.error)
                    TextButton(onClick={expanded=false;panel="Шкали"},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text(if(controls) "Згорнути шкали" else "Налаштувати шкали · 1–2–5")}
            
                    TextButton(onClick={running=!running},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text(if(running) "Пауза" else "Пуск")}
                    Button(onClick={expanded=false},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("До робочої панелі")}
                }
            }
        }
    }}
}

@Composable fun ToolScope(id:String,mode:Int,v:List<Double>,frequency:String="1k",parameterControls:(@Composable ()->Unit)?=null,measurementControls:(@Composable ()->Unit)?=null) {
    val frame=remember(id,mode,v,frequency) {runCatching {when(id) {
        "period"->{val f=if(mode==1) 1/v[0] else v[0];ScopeMath.phase(f,if(mode==2) v[1] else if(mode==3) v[1]/(360*f) else 0.0)}
        "waveform"->ScopeMath.waveform(Engineering.parse(frequency),v[0],v[1],mode,v.getOrElse(2){50.0})
        "pwm-rc"->ScopeMath.pwm(v[0],v[1],v[2],v[3],v[4],v[5])
        "rc"->{val t=if(mode==0) v[4] else SignalMath.rc(v[0],v[1],v[2],v[3],v[4],true).values[0].value;ScopeMath.rc(v[0],v[1],v[2],v[3],t)}
        else->error("Немає часової моделі")
    }}}
    frame.onSuccess {AnimatedScope(it,parameterControls,measurementControls)}.onFailure {Text(it.message?:"Перевірте дані осцилограми",color=MaterialTheme.colorScheme.error)}
}





