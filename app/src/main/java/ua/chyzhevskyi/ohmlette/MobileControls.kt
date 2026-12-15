package ua.chyzhevskyi.ohmlette

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun TouchPicker(title:String, options:List<Pair<String,String>>, selected:String, change:(String)->Unit, modifier:Modifier=Modifier, glyph:((String)->String)?=null) {
    var open by remember {mutableStateOf(false)}
    val keyboard=LocalSoftwareKeyboardController.current
    val focus=LocalFocusManager.current
    OutlinedButton(onClick={focus.clearFocus();keyboard?.hide();open=true},modifier=modifier.heightIn(min=48.dp),shape=MaterialTheme.shapes.large,contentPadding=PaddingValues(horizontal=10.dp,vertical=8.dp)) {
        Column(horizontalAlignment=Alignment.CenterHorizontally) {
            Text(selected+" ▾",style=MaterialTheme.typography.titleMedium)

        }
    }
    if(open) ModalBottomSheet(onDismissRequest={open=false},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=20.dp).padding(bottom=32.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(title,style=MaterialTheme.typography.headlineSmall)
            options.chunked(2).forEach {row->Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                row.forEach {(key,name)->OutlinedCard(onClick={change(key);open=false},modifier=Modifier.weight(1f),border=BorderStroke(if(key==selected) 2.dp else 1.dp,if(key==selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
                    Row(Modifier.fillMaxWidth().heightIn(min=80.dp).padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        if(glyph!=null) ToolGlyph(glyph(key),Modifier.size(32.dp))
                        Column {Text(key,style=MaterialTheme.typography.titleLarge);if(name!=key) Text(name,style=MaterialTheme.typography.bodySmall)}
                    }
                }}
                if(row.size==1) Spacer(Modifier.weight(1f))
            }}
        }
    }
}
val prefixNames=listOf("п" to "піко · 10⁻¹²","н" to "нано · 10⁻⁹","мк" to "мікро · 10⁻⁶","м" to "мілі · 10⁻³","без префікса" to "одиниці · 10⁰","к" to "кіло · 10³","М" to "мега · 10⁶","Г" to "гіга · 10⁹")
private val quantities=listOf("Ом" to "Опір","Ф" to "Ємність","Гн" to "Індуктивність","В" to "Напруга","А" to "Струм","Гц" to "Частота","с" to "Час")
fun quantityGlyph(key:String)=when(key) {"Ом"->"resistors";"Ф"->"caps";"Гн"->"inductor";"Гц"->"reactance";"с"->"period";else->"energy"}

@Composable fun MobileUnits() {
    val focus=LocalFocusManager.current
    val keyboard=LocalSoftwareKeyboardController.current
    var input by rememberSaveable {mutableStateOf("1")}
    var from by rememberSaveable {mutableStateOf("мк")}
    var to by rememberSaveable {mutableStateOf("н")}
    var unit by rememberSaveable {mutableStateOf("Ф")}
    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text(quantities.first {it.first==unit}.second,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
        TouchPicker("Величина",quantities,unit,{unit=it},Modifier.widthIn(min=148.dp),::quantityGlyph)

    }
    OutlinedTextField(input,{input=it},label={Text("Значення")},textStyle=MaterialTheme.typography.headlineMedium,singleLine=true,modifier=Modifier.fillMaxWidth(),keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Decimal,imeAction=androidx.compose.ui.text.input.ImeAction.Done),keyboardActions=androidx.compose.foundation.text.KeyboardActions(onDone={focus.clearFocus();keyboard?.hide()}))
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {Text("З",style=MaterialTheme.typography.labelMedium);TouchPicker("Початковий префікс",prefixNames,from,{from=it},Modifier.fillMaxWidth())}
        FilledTonalIconButton(onClick={val converted=runCatching {require(!input.any {it.isLetter() && it!='e' && it!='E'});Engineering.convert(input,Engineering.prefixes.getValue(from),Engineering.prefixes.getValue(to))};converted.onSuccess {input=Engineering.format(it);val old=from;from=to;to=old}},modifier=Modifier.size(56.dp).semantics {contentDescription="Поміняти початковий і кінцевий префікси"}) {Text("⇄",style=MaterialTheme.typography.headlineMedium)}
        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {Text("У",style=MaterialTheme.typography.labelMedium);TouchPicker("Кінцевий префікс",prefixNames,to,{to=it},Modifier.fillMaxWidth())}
    }
    val result=runCatching {require(!input.any {it.isLetter() && it!='e' && it!='E'}) {"Введіть число без префікса"};Engineering.convert(input,Engineering.prefixes.getValue(from),Engineering.prefixes.getValue(to))}
    MetricTile("Результат",result.map {java.math.BigDecimal.valueOf(it).round(java.math.MathContext(6)).stripTrailingZeros().let {n->if(kotlin.math.abs(it) in 1e-6..1e9 || it==0.0) n.toPlainString() else n.toEngineeringString()}.replace('.',',')+" "+(if(to=="без префікса") "" else to)+unit}.getOrElse {"—"})
    result.exceptionOrNull()?.let {Text(it.message?:"Введіть число",color=MaterialTheme.colorScheme.error)}
}

@Composable fun MetricTile(label:String,value:String,modifier:Modifier=Modifier,accent:Boolean=true) {
    Card(modifier.fillMaxWidth().benchPanel(accent),colors=CardDefaults.cardColors(containerColor=Color.Transparent)) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(label,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value,style=MaterialTheme.typography.headlineSmall,fontFamily=FontFamily.Monospace,color=if(accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun EngInput(label:String,value:String,unit:String,change:(String)->Unit,modifier:Modifier=Modifier,compact:Boolean=false,next:Boolean=false) {
    val scalar=Regex("^[+-]?(?:[0-9]+(?:[.,][0-9]*)?|[.,][0-9]+)(?:[eE][+-]?[0-9]+)?[pnumkMGµμ]?$").matches(value.trim())
    var expressionMode by rememberSaveable(label) {mutableStateOf(!scalar && value.isNotBlank())}
    var open by remember {mutableStateOf(false)}
    var scaleError by remember {mutableStateOf<String?>(null)}
    val suffix=if(scalar) Regex("[pnumkMGµμ]$").find(value)?.value.orEmpty() else ""
    val number=if(expressionMode || suffix.isEmpty()) value else value.dropLast(1)
    fun symbol(key:String)=when(key) {"p"->"п";"n"->"н";"u","µ","μ"->"мк";"m"->"м";"k"->"к";"G"->"Г";else->key}
    val choices=listOf("p" to "піко · 10⁻¹²","n" to "нано · 10⁻⁹","u" to "мікро · 10⁻⁶","m" to "мілі · 10⁻³","" to "без префікса","k" to "кіло · 10³","M" to "мега · 10⁶","G" to "гіга · 10⁹")
    val keyboard=LocalSoftwareKeyboardController.current
    val focus=LocalFocusManager.current
    OutlinedTextField(number,{raw->
        if(expressionMode || raw.isBlank()) change(raw)
        else if(Regex("^[+-]?(?:[0-9]*[.,]?[0-9]*)(?:[eE][+-]?[0-9]*)?$").matches(raw)) change(raw+suffix)
        else {expressionMode=true;change(raw)}
    },label={Text(label,maxLines=2,style=MaterialTheme.typography.labelMedium)},singleLine=true,
        textStyle=MaterialTheme.typography.titleMedium,
        isError=value.isNotBlank() && runCatching {Engineering.parse(value)}.isFailure,
        supportingText={if(value.isNotBlank() && runCatching {Engineering.parse(value)}.isFailure) Text("Перевірте число або вираз")},
        leadingIcon={TextButton(onClick={expressionMode=!expressionMode;if(!expressionMode) runCatching {Engineering.parse(value)}.onSuccess {change(Engineering.format(it))}},modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp).semantics {contentDescription=if(expressionMode) "Перетворити вираз на число" else "Ввести математичний вираз"},contentPadding=PaddingValues(4.dp)) {Text(if(expressionMode) "123" else "ƒx",style=MaterialTheme.typography.labelLarge)}},
        trailingIcon={TextButton(onClick={focus.clearFocus();keyboard?.hide();open=true},contentPadding=PaddingValues(horizontal=6.dp),modifier=Modifier.heightIn(min=48.dp).widthIn(min=48.dp)) {Text(if(expressionMode) unit+" ▾" else symbol(suffix)+unit+" ▾",style=MaterialTheme.typography.labelLarge)}},
        modifier=modifier.fillMaxWidth().heightIn(min=64.dp),
        keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=if(expressionMode) androidx.compose.ui.text.input.KeyboardType.Ascii else androidx.compose.ui.text.input.KeyboardType.Decimal,imeAction=if(next) androidx.compose.ui.text.input.ImeAction.Next else androidx.compose.ui.text.input.ImeAction.Done),
        keyboardActions=androidx.compose.foundation.text.KeyboardActions(onNext={focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Next)},onDone={focus.clearFocus();keyboard?.hide()}))
    if(open) ModalBottomSheet(onDismissRequest={open=false},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp).padding(bottom=24.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Одиниця · $label",style=MaterialTheme.typography.titleLarge)
            scaleError?.let {Text(it,color=MaterialTheme.colorScheme.error)}
            choices.chunked(2).forEach {row->Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {row.forEach {(key,name)->
                OutlinedCard(onClick={val raw=runCatching {val original=Engineering.parse(value);val converted=original/(when(key){"p"->1e-12;"n"->1e-9;"u"->1e-6;"m"->1e-3;"k"->1e3;"M"->1e6;"G"->1e9;else->1.0});require(converted.isFinite() && (converted!=0.0 || original==0.0)) {"Цей масштаб виходить за межі точності. Оберіть інший."};Engineering.format(converted)}.onFailure {scaleError=it.message}.getOrNull();if(raw!=null){scaleError=null;change(raw+key);expressionMode=false;open=false}},modifier=Modifier.weight(1f),border=BorderStroke(if(!expressionMode && suffix==key) 2.dp else 1.dp,if(!expressionMode && suffix==key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)) {
                    Column(Modifier.padding(12.dp).heightIn(min=48.dp)) {Text(symbol(key)+unit,style=MaterialTheme.typography.titleMedium);if(name!=key) Text(name,style=MaterialTheme.typography.bodySmall)}
                }
            }}}
            OutlinedButton(onClick={expressionMode=true;open=false},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("ƒx · Ввести формулу в базових $unit")}
            Text("Приклади: 4k7, 100n, 10k+330. Формули використовують базові одиниці. Зміна префікса зберігає фізичне значення.",style=MaterialTheme.typography.bodySmall)
        }
    }
}
@Composable fun MobileResistors() {
    var input by rememberSaveable {mutableStateOf("4.7k")}
    var series by rememberSaveable {mutableStateOf("E24")}
    var cap by rememberSaveable {mutableStateOf(false)}
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {FilterChip(!cap,{cap=false;input="4.7k"},label={Text("Резистор")},modifier=Modifier.heightIn(min=48.dp));FilterChip(cap,{cap=true;input="100n"},label={Text("Конденсатор")},modifier=Modifier.heightIn(min=48.dp))}
    EngInput(if(cap) "Потрібна ємність" else "Потрібний опір",input,if(cap) "Ф" else "Ом",{input=it})
    TouchPicker("Ряд номіналів",listOf(6,12,24,48,96).map {"E$it" to "$it значень на декаду"},series,{series=it},Modifier.fillMaxWidth())
    runCatching {Engineering.bracket(Engineering.parse(input),series.drop(1).toInt())}.onSuccess {values->
        values.forEachIndexed {i,n->MetricTile(listOf("Нижчий","Найближчий","Вищий")[i]+" · ${"%.3f".format(n.errorPercent)} %",Engineering.display(n.resistance,if(cap) "Ф" else "Ом"),accent=i==1)}
        Text("Показана похибка відносно цілі, а не допуск деталі. ${if(cap) "Ряд не гарантує доступність конкретної ємності у виробника." else ""}",style=MaterialTheme.typography.bodySmall)
    }.onFailure {Text(it.message?:"Перевірте номінал",color=MaterialTheme.colorScheme.error)}
}
