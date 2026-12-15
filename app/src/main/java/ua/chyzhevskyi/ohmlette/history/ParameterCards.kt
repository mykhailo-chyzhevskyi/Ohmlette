package ua.chyzhevskyi.ohmlette.history

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription

// Retains an unsaved editor when the parameters section leaves composition; never alters saved corrections.
private object ParameterEditDrafts {val entries=mutableMapOf<String,Pair<Int,String>>()}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun ParameterCards(parameters:JSONArray?,cardId:String,onModified:()->Unit,reviewed:Boolean=false,openPage:(Int)->Unit) {
    val prefs=LocalContext.current.getSharedPreferences("parameter-corrections",android.content.Context.MODE_PRIVATE)
    var revision by remember(cardId) {mutableStateOf(0)}
    val retainedDraft=remember(cardId) {ParameterEditDrafts.entries[cardId]}
    var editing by rememberSaveable(cardId) {mutableStateOf(retainedDraft?.first)}
    var draftJson by rememberSaveable(cardId) {mutableStateOf(retainedDraft?.second?:"{}")}
    fun cancelEdit() {ParameterEditDrafts.entries.remove(cardId);editing=null;draftJson="{}"}
    SideEffect {editing?.let {ParameterEditDrafts.entries[cardId]=it to draftJson}}
    var query by rememberSaveable(cardId) {mutableStateOf("")}
    if(parameters==null || parameters.length()==0) {
        OutlinedCard(Modifier.fillMaxWidth()) {Column(Modifier.padding(16.dp)) {
            Text("Параметри не підтверджені",style=MaterialTheme.typography.titleMedium)
            Text("AI не витягнув значень. Перевірте обмеження та PDF.")
        }}
        return
    }
    OutlinedTextField(query,{query=it},label={Text("Знайти характеристику")},singleLine=true,modifier=Modifier.fillMaxWidth(),trailingIcon={if(query.isNotEmpty()) TextButton(onClick={query=""},modifier=Modifier.heightIn(min=48.dp)) {Text("Очистити")}})
    val matching=(0 until parameters.length()).filter {index ->
        val original=parameters.optJSONObject(index)?:return@filter false
        val item=prefs.getString("$cardId:$index",null)?.let {runCatching {JSONObject(it)}.getOrNull()}?:original
        val text=listOf("name","unit","conditions","min","typ","max","quote").joinToString(" ") {item.optString(it)}
        query.trim().split(Regex("\\s+")).all {text.contains(it,true)}
    }
    if(matching.isEmpty()) Text("Немає збігів. Змініть або очистіть пошук.",style=MaterialTheme.typography.bodyMedium)
    Text("${parameters.length()} параметрів · ${if(reviewed) "перевірено вами" else "не перевірено вами"}",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
    for((kind,title) in listOf("operating" to "Робочі характеристики","absolute_maximum" to "Абсолютні максимуми","other" to "Інші характеристики")) {
        val items=matching.filter {index ->
            val itemKind=parameters.getJSONObject(index).optString("kind")
            (if(itemKind in listOf("operating","absolute_maximum")) itemKind else "other")==kind
        }.sortedBy {index->
            val original=parameters.getJSONObject(index)
            val item=prefs.getString("$cardId:$index",null)?.let {runCatching {JSONObject(it)}.getOrNull()}?:original
            componentParameterPriority(item)
        }
        if(items.isEmpty()) continue
        Text(title,style=MaterialTheme.typography.titleLarge)
        if(kind=="absolute_maximum") Text("Граничні значення — не рекомендований режим роботи.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
        items.forEach {index->
            val original=parameters.getJSONObject(index)
            val custom=remember(cardId,index,revision) {prefs.getString("$cardId:$index",null)?.let {runCatching {JSONObject(it)}.getOrNull()}}
            val item=custom?:original
            var expanded by remember(item.toString()) {mutableStateOf(false)}
            OutlinedCard(Modifier.fillMaxWidth()) {Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Text(if(custom!=null) "Ваше виправлення" else "AI · цитата PDF нижче",color=if(custom!=null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.labelSmall)
                Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(listOf(item.optString("name"),item.optString("unit")).filter {it.isNotBlank()}.joinToString(" · "),Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                    TextButton(onClick={
                        val fields=listOf("name","min","typ","max","unit","conditions").associateWith {key->item.optString(key).let {if(key in listOf("min","typ","max") && it=="не знайдено") "" else it}}
                        draftJson=JSONObject(fields).toString();editing=index
                    },modifier=Modifier.heightIn(min=48.dp).semantics {contentDescription="Виправити ${item.optString("name")}"},contentPadding=PaddingValues(horizontal=8.dp)) {Text("Виправити")}
                }
                val unitIssue=parameterUnitIssue(item.optString("name"),item.optString("unit"))
                if(unitIssue!=null) Text(unitIssue,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodyMedium)
                val largeText=LocalDensity.current.fontScale>1.3f
                if(unitIssue==null) BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val stack=largeText || maxWidth<300.dp
                    if(stack) Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        listOf("min" to "MIN","typ" to "TYP","max" to "MAX").forEach {(key,label)->ParameterValue(item,key,label)}
                    } else Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        listOf("min" to "MIN","typ" to "TYP","max" to "MAX").forEach {(key,label)->
                            ParameterValue(item,key,label,Modifier.weight(1f))
                        }
                    }
                }
                val conditions=item.optString("conditions").takeIf {it.isNotBlank() && it!="не знайдено" && it!="null"}
                Text("Умови: "+(conditions?:"не вказано — звірте PDF"),style=MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick={openPage(item.getInt("page"))},modifier=Modifier.heightIn(min=48.dp).semantics {contentDescription="PDF: ${item.optString("name")}, сторінка ${item.getInt("page")}"},contentPadding=PaddingValues(horizontal=12.dp)) {Text("PDF · с. ${item.getInt("page")}")}
                    TextButton(onClick={expanded=!expanded},modifier=Modifier.heightIn(min=48.dp).semantics {contentDescription="Цитата: ${item.optString("name")}";stateDescription=if(expanded) "Розгорнуто" else "Згорнуто"},contentPadding=PaddingValues(horizontal=12.dp)) {Text(if(expanded) "Цитата ▴" else "Цитата ▾")}
                    if(custom!=null) TextButton(onClick={prefs.edit().remove("$cardId:$index").apply();revision++;onModified()},modifier=Modifier.heightIn(min=48.dp).semantics {contentDescription="Повернути дані AI: ${item.optString("name")}"}) {Text("Повернути дані AI")}
                }
                if(expanded) Text(item.optString("quote"),style=MaterialTheme.typography.bodySmall)
            }}
        }
    }
    editing?.takeIf {it in 0 until parameters.length()}?.let {index->
        val original=parameters.getJSONObject(index)
        val draft=runCatching {JSONObject(draftJson)}.getOrElse {JSONObject()}
        val fields=listOf("name","min","typ","max","unit","conditions").associateWith {draft.optString(it)}
        var problem by remember {mutableStateOf<String?>(null)}
        AlertDialog(onDismissRequest={cancelEdit()},title={Text("Власне виправлення")},text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Оригінал і цитата збережуться. Позначку перевірки буде знято.")
            Text("Невідомі MIN/TYP/MAX — порожні.",style=MaterialTheme.typography.bodySmall)
            for((key,label) in listOf("name" to "Назва","min" to "MIN","typ" to "TYP","max" to "MAX","unit" to "Одиниця","conditions" to "Умови"))
                OutlinedTextField(fields.getValue(key),{value->draftJson=JSONObject(draftJson).put(key,value).toString()},label={Text(label)})
            problem?.let {Text(it,color=MaterialTheme.colorScheme.error)}
        }},confirmButton={TextButton(onClick={
            val values=listOf("min","typ","max").map {fields.getValue(it).trim()}.filter {it.isNotBlank() && it!="не знайдено"}
            val numbers=values.map {it.replace(',','.').toDoubleOrNull()}
            if(fields.getValue("name").isBlank() || fields.any {it.value.length>2400} || numbers.any {it==null || !it.isFinite()} || numbers.filterNotNull()!=numbers.filterNotNull().sorted()) problem="Перевірте назву, числа й порядок MIN ≤ TYP ≤ MAX. Невідомі значення залиште порожніми."
            else {
                val corrected=JSONObject(original.toString());fields.forEach {(key,value)->corrected.put(key,if(key in listOf("min","typ","max") && value.isBlank()) "не знайдено" else value)}
                prefs.edit().putString("$cardId:$index",corrected.toString()).apply();revision++;cancelEdit();onModified()
            }
        }) {Text("Зберегти")}},dismissButton={TextButton(onClick={cancelEdit()}) {Text("Скасувати")}})
    }
    Text("— значення не знайдено. Цитата вказує джерело; висновок AI слід звірити.",style=MaterialTheme.typography.bodySmall)
}

@Composable private fun ParameterValue(item:JSONObject,key:String,label:String,modifier:Modifier=Modifier) {
    Column(modifier,verticalArrangement=Arrangement.spacedBy(4.dp)) {
        val absolute=item.optString("kind")=="absolute_maximum"
        Text(if(absolute && key=="max") "MAX · межа" else label,style=MaterialTheme.typography.labelSmall,color=if(absolute) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        val value=item.optString(key,"не знайдено")
        Text(if(value.isBlank() || value=="не знайдено" || value=="null") "—" else value.replace('.',','),style=MaterialTheme.typography.titleLarge)
    }
}

