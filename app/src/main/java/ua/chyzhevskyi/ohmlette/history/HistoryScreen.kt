package ua.chyzhevskyi.ohmlette.history

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun timestamp(time: Long) = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(time))

private fun librarySearchText(record:HistoryRecord,corrections:Map<String,*>):String = buildString {
    append(record.partNumber).append(' ').append(record.resultSummary).append(' ').append(record.sourceSummary)
    val card=runCatching {JSONObject(record.resultJson)}.getOrNull()?:return@buildString
    append(' ').append(card.optJSONObject("classification")?.optString("type").orEmpty())
    for(arrayName in listOf("identity","parameters","attributes")) {
        val entries=card.optJSONArray(arrayName)?:continue
        for(index in 0 until entries.length()) {
            val original=entries.optJSONObject(index)?:continue
            val item=if(arrayName=="parameters") (corrections["${record.id}:$index"] as? String)?.let {runCatching {JSONObject(it)}.getOrNull()}?:original else original
            for(key in listOf("name","value","unit","conditions","min","typ","max")) append(' ').append(item.optString(key))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun HistoryScreen(viewModel: HistoryViewModel, addDatasheet: () -> Unit = {}) {
    val context=LocalContext.current
    val correctionPreferences=remember(context) {context.getSharedPreferences("parameter-corrections",Context.MODE_PRIVATE)}
    var correctionRevision by remember {mutableStateOf(0)}
    DisposableEffect(correctionPreferences) {
        val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener {_,_ ->correctionRevision++}
        correctionPreferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose {correctionPreferences.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    var deleting by remember { mutableStateOf<HistoryRecord?>(null) }
    var reviewing by remember { mutableStateOf<HistoryRecord?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Усі") }
    var typeFilter by rememberSaveable {mutableStateOf("")}
    var sort by rememberSaveable {mutableStateOf("Новіші")}
    var showOptions by rememberSaveable {mutableStateOf(false)}
    var documentError by remember { mutableStateOf<String?>(null) }
    var requestedLoad by remember {mutableStateOf(false)}
    LaunchedEffect(Unit) { viewModel.load(); requestedLoad=true }
    BackHandler(viewModel.selected != null) { viewModel.closeDetails() }
    if(viewModel.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
    viewModel.error?.let {
        Text(it,color=MaterialTheme.colorScheme.error)
        TextButton(onClick={viewModel.load()}) {Text("Повторити")}
    }
    val selected=viewModel.selected
    if(selected != null) {
        var section by rememberSaveable(selected.id) {mutableStateOf("Параметри")}
        if(section!="Пади") ComponentCover(selected,detail=true)
        val reviewed=selected.reviewedAt
        val card=runCatching {JSONObject(selected.resultJson)}.getOrNull()
        if(card == null) Text("Не вдалося прочитати картку",color=MaterialTheme.colorScheme.error)
        else {
            if(!card.optBoolean("partFound")) Text("Артикул не знайдено в документі",color=MaterialTheme.colorScheme.error)
            HorizontalDivider()
            fun openPdf(page: Int, citation: String = "") {
                val parameters=card.optJSONArray("parameters")
                val quotes=if(parameters==null) "" else (0 until parameters.length()).map {parameters.getJSONObject(it)}.filter {it.optInt("page")==page}.map {it.optString("quote")}.distinct().joinToString("\n\n")
                context.startActivity(Intent(context,ua.chyzhevskyi.ohmlette.PdfPreviewActivity::class.java)
                    .putExtra("documentId",card.getString("documentId")).putExtra("page",page).putExtra("quote",citation.ifBlank {quotes}.take(6000)))
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                listOf("Параметри","Пади","Запитати","Джерела").forEach {name->
                    FilterChip(selected=section==name,onClick={section=name},modifier=Modifier.heightIn(min=48.dp),label={Text(name)})
                }
            }
            if(section=="Пади") FootprintSection(selected,card,viewModel,{viewModel.setReviewed(selected.id,false)}) {page->openPdf(page)}
            if(section=="Параметри") {
            ParameterCards(card.optJSONArray("parameters"),selected.id,{viewModel.setReviewed(selected.id,false)},reviewed=reviewed!=null) {page->openPdf(page)}
            val attributes=card.optJSONArray("attributes")
            if(attributes!=null) for(i in 0 until attributes.length()) {
                val item=attributes.getJSONObject(i)
                OutlinedCard(Modifier.fillMaxWidth()) {Column(Modifier.padding(14.dp)) {
                    Text(item.optString("name"),style=MaterialTheme.typography.labelMedium)
                    Text(item.optString("value"),style=MaterialTheme.typography.titleLarge)
                    if(item.optString("conditions").isNotBlank()) Text(item.optString("conditions"),style=MaterialTheme.typography.bodySmall)
                    TextButton(onClick={openPdf(item.optInt("page",1),item.optString("quote"))}) {Text("Джерело · с. ${item.optInt("page",1)}")}
                }}
            }
            val identity=card.optJSONArray("identity")
            if(identity!=null) for(i in 0 until identity.length()) {
                val item=identity.getJSONObject(i)
                val label=if(item.optString("name")=="manufacturer") "Виробник" else "Корпус"
                OutlinedCard(Modifier.fillMaxWidth()) {Column(Modifier.padding(14.dp)) {
                    Text("$label · ${item.optString("value")}",style=MaterialTheme.typography.titleMedium)
                    Text(item.optString("quote"),style=MaterialTheme.typography.bodySmall)
                    TextButton(onClick={openPdf(item.getInt("page"),item.optString("quote"))}) {Text("Джерело · сторінка ${item.getInt("page")}")}
                }}
            }
            val missing=card.optJSONArray("missingFields")
            if(missing!=null && missing.length()>0) {
                Text("Не витягнуто за шаблоном",style=MaterialTheme.typography.titleMedium)
                Text((0 until missing.length()).joinToString(" · ") {missing.getString(it)},style=MaterialTheme.typography.bodySmall)
                Text("Дані можуть бути в PDF. Перевірте джерело.",style=MaterialTheme.typography.bodySmall)
            }

            }
            if(section=="Запитати") DocumentQuestions(selected,card) {page,quote->openPdf(page,quote)}
            if(section=="Джерела") {
            Text("Створено ${timestamp(selected.createdAt)}",style=MaterialTheme.typography.labelMedium)
            Text(selected.sourceSummary,style=MaterialTheme.typography.bodySmall)
            PdfCacheStatus(selected.resultJson)
            val limitations=card.optJSONArray("limitations")
            if(limitations != null) for(i in 0 until limitations.length()) Text(limitations.getString(i),style=MaterialTheme.typography.bodySmall)
            documentError?.let {Text(it,color=MaterialTheme.colorScheme.error)}
            val evidence=card.optJSONArray("evidence")
            if(evidence == null || evidence.length()==0) Text("Фрагментів немає.")
            else for(i in 0 until evidence.length()) {
                val item=evidence.getJSONObject(i)
                var expanded by remember(selected.id,i) {mutableStateOf(i == 0)}
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick={expanded=!expanded}) {Text("Сторінка ${item.getInt("page")} · ${if(expanded) "Згорнути" else "Фрагмент"}")}
                        if(expanded) {
                            Text(item.getString("quote"),style=MaterialTheme.typography.bodyMedium)
                            TextButton(onClick={openPdf(item.getInt("page"))}) {Text("Відкрити сторінку PDF")}
                        }
                    }
                }
            }
            }
            if(section!="Пади") OutlinedButton(onClick={openPdf(1)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Відкрити PDF")}
        if(reviewed == null && section!="Пади") {
            Button(onClick={reviewing=selected},enabled=!viewModel.loading && card != null,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Позначити перевіреною")}
        } else if(reviewed != null && section!="Пади") {
            TextButton(onClick={viewModel.setReviewed(selected.id,false)},enabled=!viewModel.loading) {Text("Зняти позначку")}
        }
            Text("Картка й правки — офлайн. PDF зберігається після першого відкриття.",style=MaterialTheme.typography.bodySmall)
        }
        HorizontalDivider()
        TextButton(onClick={deleting=selected},enabled=!viewModel.loading) {Text("Видалити картку",color=MaterialTheme.colorScheme.error)}
    } else {
        OutlinedTextField(query,{query=it},label={Text("Знайти картку")},singleLine=true,modifier=Modifier.fillMaxWidth(),trailingIcon={if(query.isNotEmpty()) TextButton(onClick={query=""},modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp)) {Text("Очистити")}})
        FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf("Усі","Неперевірені","Перевірені").forEach { value ->
                FilterChip(selected=filter == value,onClick={filter=value},label={Text(value)},modifier=Modifier.heightIn(min=48.dp))
            }
        }
        val typeOptions=remember(viewModel.records) {viewModel.records.map {record ->
            val classification=runCatching {JSONObject(record.resultJson).optJSONObject("classification")}.getOrNull()
            (classification?.optString("type")?.ifBlank {"unknown"}?:"unknown") to record.resultSummary
        }.distinctBy {it.first}.sortedBy {it.second}}
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            TextButton(onClick={showOptions=!showOptions},modifier=Modifier.heightIn(min=48.dp)) {Text("Тип і порядок ${if(showOptions) "▴" else "▾"}")}
            if(query.isNotBlank() || filter!="Усі" || typeFilter.isNotEmpty() || sort!="Новіші") TextButton(onClick={query="";filter="Усі";typeFilter="";sort="Новіші"},modifier=Modifier.heightIn(min=48.dp)) {Text("Скинути все")}
        }
        if(showOptions) {
            Text("Тип компонента",style=MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                (listOf("" to "Усі типи")+typeOptions).forEach {(key,label)->FilterChip(selected=typeFilter==key,onClick={typeFilter=key},label={Text(label)},modifier=Modifier.heightIn(min=48.dp))}
            }
            Text("Порядок",style=MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                listOf("Новіші","Старіші","Артикул А–Я").forEach {name->FilterChip(selected=sort==name,onClick={sort=name},label={Text(name)},modifier=Modifier.heightIn(min=48.dp))}
            }
        }
        val searchable=remember(viewModel.records,correctionRevision) {
            val corrections=correctionPreferences.all
            viewModel.records.associate {it.id to librarySearchText(it,corrections)}
        }
        val recordTypes=remember(viewModel.records) {viewModel.records.associate {record ->record.id to runCatching {JSONObject(record.resultJson).optJSONObject("classification")?.optString("type")?.ifBlank {"unknown"}?:"unknown"}.getOrDefault("unknown")}}
        val visible=viewModel.records.filter { record ->
            val type=recordTypes[record.id]
            query.trim().split(Regex("\\s+")).all {searchable[record.id].orEmpty().contains(it,true)} &&
                (typeFilter.isEmpty() || type==typeFilter) && when(filter) {"Неперевірені"->record.reviewedAt == null;"Перевірені"->record.reviewedAt != null;else->true}
        }.let {records->when(sort) {"Старіші"->records.sortedBy {it.createdAt};"Артикул А–Я"->records.sortedBy {it.partNumber.lowercase(Locale.ROOT)};else->records.sortedByDescending {it.createdAt}}}
        if(!requestedLoad || viewModel.loading) Text(if(viewModel.records.isEmpty()) "Завантажуємо бібліотеку…" else "Оновлюємо бібліотеку…",style=MaterialTheme.typography.bodySmall)
        else if(viewModel.error==null) Text("${visible.size} з ${viewModel.records.size} карток · $sort${if(typeFilter.isNotEmpty()) " · ${typeOptions.find {it.first==typeFilter}?.second?:typeFilter}" else ""}",style=MaterialTheme.typography.bodySmall)
        if(requestedLoad && !viewModel.loading && viewModel.error == null && visible.isEmpty()) {
            if(viewModel.records.isEmpty()) {
                Text("Карток ще немає",style=MaterialTheme.typography.titleMedium)
                Text("Додайте даташит — картка збережеться автоматично.")
                Button(onClick=addDatasheet) {Text("Додати даташит")}
            } else Text("Немає збігів. Змініть пошук або фільтр.")
        }
        visible.forEach { record ->
            ComponentCover(record,enabled=!viewModel.loading) {documentError=null;viewModel.open(record.id)}
        }

    }
    reviewing?.let { record ->
        AlertDialog(onDismissRequest={reviewing=null},title={Text("Картку перевірено?")},
            text={Text("Звірено тип, MIN/TYP/MAX, одиниці й умови з PDF? Позначка охоплює картку та ваші правки. Оригінал AI не змінюється.")},
            confirmButton={TextButton(onClick={reviewing=null;viewModel.setReviewed(record.id,true)}) {Text("Підтвердити")}},
            dismissButton={TextButton(onClick={reviewing=null}) {Text("Ще ні")}})
    }
    deleting?.let { record ->
        AlertDialog(onDismissRequest={deleting=null},title={Text("Видалити картку?")},
            text={Text("${record.partNumber}, ${timestamp(record.createdAt)}. Цю дію не можна скасувати.")},
            confirmButton={TextButton(onClick={deleting=null;viewModel.delete(record.id)}) {Text("Видалити")}},
            dismissButton={TextButton(onClick={deleting=null}) {Text("Залишити")}})
    }
}

