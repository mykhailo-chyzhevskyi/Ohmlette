package ua.chyzhevskyi.ohmlette.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ua.chyzhevskyi.ohmlette.*
import ua.chyzhevskyi.ohmlette.calculations.components.Marking
import ua.chyzhevskyi.ohmlette.calculations.core.*

private val bandColours=listOf(Color.Black,Color(0xFF795548),Color(0xFFF44336),Color(0xFFFF9800),Color(0xFFFFEB3B),Color(0xFF4CAF50),Color(0xFF2196F3),Color(0xFF9C27B0),Color.Gray,Color.White,Color(0xFFD4AF37),Color(0xFFC0C0C0))
@Composable fun MarkingScreen() {
    var mode by rememberSaveable {mutableStateOf("SMD-резистор")};var input by rememberSaveable {mutableStateOf("472")}
    var five by rememberSaveable {mutableStateOf(false)}
    var bands by rememberSaveable {mutableStateOf(listOf(4,7,2,10))}
    TouchPicker("Система маркування",listOf("SMD-резистор" to "3/4 цифри, R-код, EIA-96","Конденсатор" to "Три цифри, номінал у пФ","Кольорові кільця" to "4 або 5 смуг"),mode,{mode=it;input=if(it=="Конденсатор") "104K" else "472"},Modifier.fillMaxWidth())
    if(mode!="Кольорові кільця") {
        Box(Modifier.fillMaxWidth(),contentAlignment=androidx.compose.ui.Alignment.Center) {ToolGlyph(if(mode=="Конденсатор") "caps" else "resistors",Modifier.size(80.dp))}
        OutlinedTextField(input,{input=it},label={Text("Маркування на компоненті")},modifier=Modifier.fillMaxWidth(),singleLine=true)
        runCatching {val cap=mode=="Конденсатор";Calculation(listOf(Measure("Номінал",if(cap) Marking.capacitor(input) else Marking.resistor(input),if(cap) "Ф" else "Ом")),listOf(if(cap) "Три цифри позначають ємність у пФ. J=±5%, K=±10%, M=±20%; без літери допуск не визначається." else "Цифровий, R/K/M-код або EIA-96. Короткий код не визначає тип будь-якого компонента; спочатку переконайтеся, що це резистор."))}.onSuccess {ResultPanel("Маркування",it,input)}.onFailure {Text(it.message?:"Невідомий код",color=MaterialTheme.colorScheme.error)}
    } else {
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {FilterChip(!five,{five=false;bands=listOf(4,7,2,10)},label={Text("4 смуги")});FilterChip(five,{five=true;bands=listOf(4,7,0,1,1)},label={Text("5 смуг")})}
        Canvas(Modifier.fillMaxWidth().height(100.dp)) {
            drawLine(Color.LightGray,Offset(0f,size.height/2),Offset(size.width,size.height/2),4.dp.toPx())
            drawRoundRect(Color(0xFFCDAA78),Offset(size.width*.08f,size.height*.15f),Size(size.width*.84f,size.height*.7f),androidx.compose.ui.geometry.CornerRadius(14.dp.toPx()))
            bands.forEachIndexed {i,c->val x=size.width*(.19f+i*(.62f/(bands.size-1)));drawRect(bandColours[c],Offset(x,size.height*.15f),Size(size.width*.045f,size.height*.7f))}
        }
        val tolerance=mapOf(1 to 1.0,2 to 2.0,5 to .5,6 to .25,7 to .1,8 to .05,10 to 5.0,11 to 10.0)
        bands.forEachIndexed {i,colour->
            val toleranceBand=i==bands.lastIndex;val multiplierBand=i==bands.lastIndex-1
            val allowed=if(toleranceBand) tolerance.keys.toList() else if(multiplierBand) (0..11).toList() else (if(i==0) 1..9 else 0..9).toList()
            Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(if(toleranceBand) "Допуск" else if(multiplierBand) "Множник" else "Цифра ${i+1}",modifier=Modifier.weight(1f))
                TouchPicker("Смуга ${i+1}",allowed.map {Marking.colours[it] to (if(toleranceBand) "±${tolerance[it]}%" else if(multiplierBand) "×10^${if(it==10) -1 else if(it==11) -2 else it}" else it.toString())},Marking.colours[colour],{value->bands=bands.toMutableList().also {it[i]=Marking.colours.indexOf(value)}},Modifier.weight(1.3f))
            }
        }
        val multiplier=bands[bands.lastIndex-1];val r=Marking.bands(bands.take(if(five) 3 else 2),if(multiplier==10) -1 else if(multiplier==11) -2 else multiplier,tolerance.getValue(bands.last()))
        ResultPanel("Кольорові кільця",Calculation(listOf(Measure("Опір",r.first,"Ом"),Measure("Допуск ±",r.second,"%"))))
    }
}
