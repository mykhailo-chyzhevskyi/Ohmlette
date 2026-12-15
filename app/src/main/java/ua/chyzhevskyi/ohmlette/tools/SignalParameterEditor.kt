package ua.chyzhevskyi.ohmlette.tools

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import ua.chyzhevskyi.ohmlette.Engineering
import kotlin.math.*

/** Edits the same raw engineering string as the form; invalid edits remain visible. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun SignalParameterEditor(fields:List<ToolField>, values:List<String>, change:(Int,String)->Unit) {
    var editing by rememberSaveable(fields) { mutableIntStateOf(-1) }
    Text("Параметри сигналу · натисніть для зміни", style=MaterialTheme.typography.labelMedium)
    val columns=if(LocalDensity.current.fontScale>1.25f) 1 else 2
    fields.indices.toList().chunked(columns).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            row.forEach { i ->
                OutlinedButton(onClick={editing=i}, modifier=Modifier.weight(1f).heightIn(min=56.dp),contentPadding=PaddingValues(10.dp)) {
                    Column { Text(fields[i].label,style=MaterialTheme.typography.labelSmall)
                        val number=runCatching {Engineering.parse(values[i])}.getOrNull()
                        Text((number?.let {displayMeasure(it,fields[i].unit)} ?: values[i]),style=MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if(row.size==1 && columns==2) Spacer(Modifier.weight(1f))
        }
    }
    if(editing in fields.indices) {
        val i=editing; val field=fields[i]
        ModalBottomSheet(onDismissRequest={editing=-1}) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal=20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(field.label,style=MaterialTheme.typography.titleLarge)
                NumberInput(field,values[i],{change(i,it)})
                val value=runCatching {Engineering.parse(values[i])}.getOrNull()?.takeIf {it.isFinite()}
                if(value==null) Text("Введіть число або інженерний вираз",color=MaterialTheme.colorScheme.error)
                else {
                    var fine by rememberSaveable(i) {mutableStateOf(false)}
                    val decade=10.0.pow(floor(log10(if(value==0.0) 1.0 else abs(value).coerceAtLeast(1e-12))))
                    val step=when(field.unit) {
                        "%"->if(fine) .1 else 1.0
                        "°"->if(fine) 1.0 else 15.0
                        else->decade*(if(fine) .01 else .1)
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        FilterChip(!fine,{fine=false},label={Text("Грубо")},modifier=Modifier.heightIn(min=48.dp))
                        FilterChip(fine,{fine=true},label={Text("Точно")},modifier=Modifier.heightIn(min=48.dp))
                    }
                    Text("Крок: ${displayMeasure(step,field.unit)}",style=MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        listOf(-1 to "−",1 to "+").forEach {(direction,label)->
                            OutlinedButton(onClick={
                                var next=value+direction*step
                                if(field.unit=="%") next=next.coerceIn(0.0,100.0)
                                if(field.unit=="Гц" || (field.unit=="В" && field.label.contains("Амплітуда"))) next=next.coerceAtLeast(if(field.unit=="Гц") 1e-12 else 0.0)
                                change(i,Engineering.format(next))
                            },modifier=Modifier.weight(1f).heightIn(min=48.dp)) {Text("$label ${displayMeasure(step,field.unit)}")}
                        }
                    }
                    val logarithmic=field.unit=="Гц"
                    // Keep the slider range stable while dragging; exact input has no slider limit.
                    val anchor=remember(i) {max(abs(value),1.0).coerceAtMost(1e30)}
                    val range=when(field.unit) {
                        "Гц" -> -3f..9f
                        "%" -> 0f..100f
                        "°" -> -360f..360f
                        "В" -> if(field.label.contains("Амплітуда")) 0f..(anchor*2).toFloat() else (-anchor*2).toFloat()..(anchor*2).toFloat()
                        else -> null
                    }
                    range?.let {
                        val position=if(logarithmic) log10(value.coerceAtLeast(1e-3)).toFloat() else value.toFloat()
                        Text(if(logarithmic) "Частота · логарифмічна шкала" else "Швидке налаштування",style=MaterialTheme.typography.labelMedium)
                        Slider(value=position.coerceIn(it.start,it.endInclusive),onValueChange={p->change(i,Engineering.format(if(logarithmic) 10.0.pow(p.toDouble()) else p.toDouble()))},valueRange=it)
                        val low=if(logarithmic) 10.0.pow(it.start.toDouble()) else it.start.toDouble()
                        val high=if(logarithmic) 10.0.pow(it.endInclusive.toDouble()) else it.endInclusive.toDouble()
                        Text("${displayMeasure(low,field.unit)} … ${displayMeasure(high,field.unit)} · точне поле приймає значення поза шкалою",style=MaterialTheme.typography.bodySmall)
                    }
                }
                Button(onClick={editing=-1},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Готово")}
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

