package ua.chyzhevskyi.ohmlette.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.chyzhevskyi.ohmlette.*
import ua.chyzhevskyi.ohmlette.calculations.sensors.ThermistorTable
import ua.chyzhevskyi.ohmlette.calculations.sensors.ThermistorPoint
import ua.chyzhevskyi.ohmlette.calculations.core.*

@Composable fun ThermistorTableScreen() {
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    val prefs=remember {context.getSharedPreferences("thermistor-table",0)}
    var text by rememberSaveable {mutableStateOf(prefs.getString("table",null)?:"T_C;R_ohm\n0;33620\n25;10000\n50;3588\n75;1492\n100;697.5")}
    var tempColumn by rememberSaveable {mutableStateOf(prefs.getString("tColumn","1")!!)};var resistanceColumn by rememberSaveable {mutableStateOf(prefs.getString("rColumn","2")!!)}
    var source by rememberSaveable {mutableStateOf(prefs.getString("source",null)?:"Приклад таблиці · замініть даними виробника")}
    var input by rememberSaveable {mutableStateOf("25")};var temperature by rememberSaveable {mutableStateOf(true)}
    var problem by remember {mutableStateOf<String?>(null)};var busy by remember {mutableStateOf(false)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri->if(uri!=null) scope.launch {
        busy=true;problem=null
        val read=withContext(Dispatchers.IO) {runCatching {context.contentResolver.openInputStream(uri)?.use {stream->val buffer=ByteArray(200001);var total=0;while(total<buffer.size) {val n=stream.read(buffer,total,buffer.size-total);if(n<0) break;total+=n};require(total<=200000) {"Таблиця завелика: максимум 200 КБ"};buffer.copyOf(total).toString(Charsets.UTF_8).removePrefix("\uFEFF")}?:error("Не вдалося прочитати файл")}}
        read.onSuccess {text=it;source="Імпортована таблиця"}.onFailure {problem=it.message};busy=false
    }}
    Text(source,style=MaterialTheme.typography.bodySmall)
    OutlinedButton(onClick={picker.launch(arrayOf("text/*","application/csv","application/octet-stream"))},enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) {Text(if(busy) "Читання…" else "Імпортувати CSV / TSV")}
    OutlinedTextField(text,{text=it;source="Вставлена / відредагована таблиця"},label={Text("Температура °C і опір в Омах")},modifier=Modifier.fillMaxWidth(),minLines=5,maxLines=9)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {NumberInput(ToolField("Колонка T","№","1"),tempColumn,{tempColumn=it},Modifier.weight(1f));NumberInput(ToolField("Колонка R","№","2"),resistanceColumn,{resistanceColumn=it},Modifier.weight(1f))}
    Text("Роздільники: ;, табуляція, кома або пробіли. Для десяткової коми використовуйте ; між колонками. Перша строка може містити заголовки.",style=MaterialTheme.typography.bodySmall)
    val tableKey=text+"|"+tempColumn+"|"+resistanceColumn
    val parsedState by produceState<Pair<String,Result<List<ThermistorPoint>>>>(tableKey to Result.failure(IllegalStateException("Обробка таблиці…")),tableKey) {
        value=tableKey to withContext(Dispatchers.Default) {runCatching {ThermistorTable.parse(text,tempColumn.toInt()-1,resistanceColumn.toInt()-1)}}
    }
    val parsed=if(parsedState.first==tableKey) parsedState.second else Result.failure(IllegalStateException("Обробка таблиці…"))
    parsed.onSuccess {p->
        Text("${p.size} точок · ${p.first().temperature}…${p.last().temperature} °C")
        PlotPreview(Plot("Таблиця виробника",p.map {it.temperature to it.resistance},"°C","Ом"))
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {FilterChip(temperature,{temperature=true;input="25"},label={Text("T → R")});FilterChip(!temperature,{temperature=false;input="10k"},label={Text("R → T")})}
        NumberInput(ToolField(if(temperature) "Температура" else "Опір",if(temperature) "°C" else "Ом",""),input,{input=it})
        runCatching {ThermistorTable.interpolate(p,Engineering.parse(input),temperature)}.onSuccess {value->ResultPanel("NTC за таблицею",Calculation(listOf(Measure(if(temperature) "Опір" else "Температура",value,if(temperature) "Ом" else "°C")),listOf("Інтерполяція log(R) між сусідніми температурами. За межі таблиці не виходимо.")))}.onFailure {Text(it.message?:"Перевірте значення",color=MaterialTheme.colorScheme.error)}
        Button(onClick={prefs.edit().putString("table",text).putString("source",source).putString("tColumn",tempColumn).putString("rColumn",resistanceColumn).apply();problem="Таблицю збережено офлайн"},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Зберегти таблицю")}
    }.onFailure {Text(it.message?:"Перевірте таблицю",color=MaterialTheme.colorScheme.error)}
    problem?.let {Text(it)}
}
