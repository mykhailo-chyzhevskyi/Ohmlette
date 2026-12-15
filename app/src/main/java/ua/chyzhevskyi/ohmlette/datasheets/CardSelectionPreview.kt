package ua.chyzhevskyi.ohmlette.datasheets

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

/** Copies the response so saved selection never mutates the analysis or its citations. */
internal fun selectedAnalysisCard(original:JSONObject,selected:Set<Int>,selectedAttributes:Set<Int> = emptySet()):JSONObject {
    val parameters=original.getJSONArray("parameters")
    val attributes=original.optJSONArray("attributes")?:JSONArray()
    val indices=selected.filter {it in 0 until parameters.length()}.sorted()
    val attributeIndices=selectedAttributes.filter {it in 0 until attributes.length()}.sorted()
    return JSONObject(original.toString()).apply {
        put("parameters",JSONArray().apply {indices.forEach {put(JSONObject(parameters.getJSONObject(it).toString()))}})
        if(original.has("attributes")) put("attributes",JSONArray().apply {attributeIndices.forEach {put(JSONObject(attributes.getJSONObject(it).toString()))}})
        put("originalAnalysis",JSONObject(original.toString()))
        put("localSelection",JSONObject().put("parameterIndices",JSONArray(indices)).put("attributeIndices",JSONArray(attributeIndices)).put("originalParameterCount",parameters.length()).put("originalAttributeCount",attributes.length()).put("totalAvailable",parameters.length()+attributes.length()).put("selectedCount",indices.size+attributeIndices.size))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CardSelectionPreview(result:JSONObject,selected:Set<Int>,selectedAttributes:Set<Int>,enabled:Boolean,onSelect:(Set<Int>)->Unit,onSelectAttributes:(Set<Int>)->Unit,onSave:()->Unit,onDiscard:()->Unit) {
    val parameters=result.optJSONArray("parameters")?:JSONArray()
    val attributes=result.optJSONArray("attributes")?:JSONArray()
    val unknown=result.optJSONObject("classification")?.optString("type")=="unknown"
    val count=selected.count {it in 0 until parameters.length()}+selectedAttributes.count {it in 0 until attributes.length()}
    var confirmSave by rememberSaveable {mutableStateOf(false)}
    var confirmDiscard by rememberSaveable {mutableStateOf(false)}
    Text(result.optString("partNumber"),style=MaterialTheme.typography.headlineSmall)
    Text(result.optJSONObject("classification")?.optString("label").orEmpty(),style=MaterialTheme.typography.titleMedium)
    Text("Оберіть, що зберегти",style=MaterialTheme.typography.titleLarge)
    Text("$count із ${parameters.length()+attributes.length()} характеристик · ще не збережено",style=MaterialTheme.typography.labelLarge)
    if(unknown) Text("Тип не визначено. Перевірте PDF перед збереженням.",color=MaterialTheme.colorScheme.error)
    if(!result.optBoolean("partFound")) Text("Артикул не підтверджено в PDF.",color=MaterialTheme.colorScheme.error)
    if(parameters.length()+attributes.length()==0) Text("Характеристик немає. Можна зберегти лише джерела та наявні дані компонента.")
    Button(onClick={if(unknown || count==0 || !result.optBoolean("partFound")) confirmSave=true else onSave()},enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Зберегти картку · $count характеристик")}
    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        TextButton(onClick={onSelect((0 until parameters.length()).toSet());onSelectAttributes((0 until attributes.length()).toSet())},enabled=enabled,modifier=Modifier.heightIn(min=48.dp)) {Text("Обрати всі")}
        TextButton(onClick={onSelect(emptySet());onSelectAttributes(emptySet())},enabled=enabled,modifier=Modifier.heightIn(min=48.dp)) {Text("Зняти всі")}
    }
    val summary=(selected.sorted().mapNotNull {index->parameters.optJSONObject(index)?.let {parameterSelectionSummary(it)}}+
        selectedAttributes.sorted().mapNotNull {index->attributes.optJSONObject(index)?.let {"${it.optString("name")} · ${it.optString("value")}"}}).take(3)
    if(summary.isNotEmpty()) {
        Text("Головне у виборі",style=MaterialTheme.typography.titleMedium)
        summary.forEach {Text(it,style=MaterialTheme.typography.bodyMedium)}
    }
    if(attributes.length()>0) {
        Text("Властивості й призначення",style=MaterialTheme.typography.titleMedium)
        for(index in 0 until attributes.length()) {
            val item=attributes.getJSONObject(index)
            var expanded by remember(result,index) {mutableStateOf(false)}
            OutlinedCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().toggleable(value=index in selectedAttributes,enabled=enabled,role=Role.Checkbox,onValueChange={checked->onSelectAttributes(if(checked) selectedAttributes+index else selectedAttributes-index)}).padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Checkbox(checked=index in selectedAttributes,onCheckedChange=null,enabled=enabled)
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text("${item.optString("name")} · ${item.optString("value")}",style=MaterialTheme.typography.titleSmall)
                        Text("Умови: ${item.optString("conditions","не знайдено")}",style=MaterialTheme.typography.bodySmall)
                    }
                }
                TextButton(onClick={expanded=!expanded},modifier=Modifier.heightIn(min=48.dp)) {Text("Джерело · с. ${item.optInt("page")} ${if(expanded) "▴" else "▾"}")}
                if(expanded) Text(item.optString("quote"),Modifier.padding(12.dp),style=MaterialTheme.typography.bodySmall)
            }
        }
    }
    for((kind,title) in listOf("operating" to "Робочі","absolute_maximum" to "Абсолютні максимуми","other" to "Інші")) {
        val indices=(0 until parameters.length()).filter {index->parameters.getJSONObject(index).optString("kind").let {if(it in listOf("operating","absolute_maximum")) it else "other"}==kind}
        if(indices.isEmpty()) continue
        Text(title,style=MaterialTheme.typography.titleMedium)
        if(kind=="absolute_maximum") Text("Граничні значення — не робочий режим.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
        indices.forEach {index->
            val item=parameters.getJSONObject(index)
            var expanded by remember(result,index) {mutableStateOf(false)}
            OutlinedCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().toggleable(value=index in selected,enabled=enabled,role=Role.Checkbox,onValueChange={checked->onSelect(if(checked) selected+index else selected-index)}).padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Checkbox(checked=index in selected,onCheckedChange=null,enabled=enabled)
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text(parameterSelectionSummary(item),style=MaterialTheme.typography.titleSmall)
                        Text("Умови: ${item.optString("conditions","не знайдено")}",style=MaterialTheme.typography.bodySmall)
                    }
                }
                TextButton(onClick={expanded=!expanded},modifier=Modifier.heightIn(min=48.dp)) {Text("Джерело · с. ${item.optInt("page")} ${if(expanded) "▴" else "▾"}")}
                if(expanded) Text(item.optString("quote"),Modifier.padding(horizontal=12.dp,vertical=8.dp),style=MaterialTheme.typography.bodySmall)
            }
        }
    }
    Text("Цитати, виробник/корпус, джерела й наявні пади збережуться. Повний аналіз залишиться в даних картки.",style=MaterialTheme.typography.bodySmall)
    TextButton(onClick={confirmDiscard=true},enabled=enabled,modifier=Modifier.heightIn(min=48.dp)) {Text("Інший даташит")}
    if(confirmSave) AlertDialog(onDismissRequest={confirmSave=false},title={Text("Зберегти обмежені дані?")},text={Text("Вибрано $count характеристик. Тип або артикул можуть бути непідтверджені. Картка залишиться неперевіреною.")},confirmButton={TextButton(onClick={confirmSave=false;onSave()},enabled=enabled) {Text("Зберегти")}},dismissButton={TextButton(onClick={confirmSave=false}) {Text("Назад")}})
    if(confirmDiscard) AlertDialog(onDismissRequest={confirmDiscard=false},title={Text("Відкинути цей аналіз?")},text={Text("Вибрані дані ще не збережено.")},confirmButton={TextButton(onClick={confirmDiscard=false;onDiscard()},enabled=enabled) {Text("Відкинути")}},dismissButton={TextButton(onClick={confirmDiscard=false}) {Text("Залишити")}})
}

private fun parameterSelectionSummary(item:JSONObject):String {
    val values=listOf("min" to "MIN","typ" to "TYP","max" to "MAX").mapNotNull {(key,label)->item.optString(key).takeIf {it.isNotBlank() && it!="не знайдено" && it!="null"}?.let {"$label ${it.replace('.',',')}"}}
    return item.optString("name")+" · "+(if(values.isEmpty()) "—" else values.joinToString(" / "))+" "+item.optString("unit")
}
