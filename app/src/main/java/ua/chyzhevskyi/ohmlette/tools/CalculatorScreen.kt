package ua.chyzhevskyi.ohmlette.tools

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import ua.chyzhevskyi.ohmlette.*
import ua.chyzhevskyi.ohmlette.calculations.core.EngineeringExpression

@Composable fun CalculatorScreen() {
    val context=LocalContext.current
    val prefs=remember {context.getSharedPreferences("calculator",0)}
    var input by rememberSaveable(stateSaver=TextFieldValue.Saver) {mutableStateOf(TextFieldValue("1/(2*pi*10k*100n)"))}
    var ans by rememberSaveable {mutableStateOf<Double?>(null)}
    var history by remember {mutableStateOf(runCatching {val a=JSONArray(prefs.getString("history","[]"));(0 until a.length()).map {a.getString(it)}}.getOrDefault(emptyList()))}
    var expanded by rememberSaveable {mutableStateOf(false)}
    var copied by remember(input.text) {mutableStateOf(false)}
    fun insert(text:String) {val lo=input.selection.min;val hi=input.selection.max;input=TextFieldValue(input.text.replaceRange(lo,hi,text),TextRange(lo+text.length))}
    val value=runCatching {EngineeringExpression.evaluate(input.text,ans)}
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
    OutlinedTextField(input,{input=it},label={Text("Вираз")},modifier=Modifier.fillMaxWidth(),textStyle=MaterialTheme.typography.titleLarge,minLines=2,keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Ascii))
    MetricTile("Результат · без фізичної одиниці",value.map {Engineering.format(it).replace('.',',')}.getOrElse {"—"})
    // Keep the keypad stationary while an incomplete expression becomes valid.
    Box(Modifier.fillMaxWidth().height(36.dp)) {
        Text(value.exceptionOrNull()?.message ?: "",color=MaterialTheme.colorScheme.error,
            style=MaterialTheme.typography.bodySmall,maxLines=2)
    }
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {listOf("p","n","u","m","k","M","G").forEach {key->OutlinedButton(onClick={insert(key)},contentPadding=PaddingValues(8.dp),modifier=Modifier.heightIn(min=48.dp)) {Text(if(key=="u") "µ" else key)}}}
    listOf(listOf("AC","(",")","⌫"),listOf("7","8","9","/"),listOf("4","5","6","*"),listOf("1","2","3","-"),listOf("0",".","^","+"),listOf("pi","sqrt(","Ans","=")).forEach {row->
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {row.forEach {key->
            FilledTonalButton(onClick={when(key) {
                "AC"->input=TextFieldValue("")
                "⌫"->{if(input.selection.collapsed && input.selection.start>0) {val p=input.selection.start;input=TextFieldValue(input.text.removeRange(p-1,p),TextRange(p-1))} else if(!input.selection.collapsed) insert("")}
                "="->value.onSuccess {answer->ans=answer;val entry=input.text+" = "+Engineering.format(answer);history=(listOf(entry)+history.filter {it!=entry}).take(30);prefs.edit().putString("history",JSONArray(history).toString()).apply()}
                else->insert(key)
            }},modifier=Modifier.weight(1f).heightIn(min=52.dp),contentPadding=PaddingValues(4.dp),colors=ButtonDefaults.filledTonalButtonColors(containerColor=if(key=="=") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,contentColor=if(key=="=") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)) {Text(key,style=MaterialTheme.typography.titleLarge)}
        }}
    }
    Text("m ≠ M · 4k7 = 4,7 к · кути sin/cos у радіанах · десяткова кома дозволена; аргументи функцій розділяйте ;",style=MaterialTheme.typography.bodySmall)
    OutlinedButton(onClick={value.onSuccess {copyText(context,Engineering.format(it));copied=true}},enabled=value.isSuccess,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text(if(copied) "Скопійовано" else "Копіювати")}
    TextButton(onClick={expanded=!expanded},modifier=Modifier.heightIn(min=48.dp)) {Text("Історія · ${history.size}")}
    if(expanded) history.forEach {entry->OutlinedCard(onClick={input=TextFieldValue(entry.substringBefore(" = "))},modifier=Modifier.fillMaxWidth()) {Text(entry,Modifier.padding(14.dp))}}
    }
}
