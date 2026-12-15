package ua.chyzhevskyi.ohmlette.history

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.*

@Composable fun FootprintPanel(record:HistoryRecord,card:JSONObject,onModified:()->Unit,openPage:(Int)->Unit) {
    val context=LocalContext.current
    val prefs=context.getSharedPreferences("pad-corrections",0)
    val original=card.optJSONObject("footprint")
    if(original==null) {Text("У цій картці ще немає падів. Створіть картку повторно з увімкненим аналізом без кешу.");return}
    var revision by remember(record.id) {mutableStateOf(0)}
    val geometry=remember(record.id,revision) {runCatching {prefs.getString(record.id,null)?.let {JSONObject(it)}}.getOrNull()?:JSONObject(original.toString())}
    val pads=geometry.optJSONArray("pads")?:JSONArray()
    var selected by rememberSaveable(record.id) {mutableStateOf(0)}
    var editing by rememberSaveable(record.id) {mutableStateOf(false)}
    var copied by remember {mutableStateOf(false)}
    var exportMessage by remember {mutableStateOf<String?>(null)}
    var exporting by remember {mutableStateOf(false)}
    var pendingExport by rememberSaveable(record.id) {mutableStateOf<String?>(null)}
    var exportDialog by remember {mutableStateOf(false)}
    var exportGuide by remember {mutableStateOf(false)}
    var savedUri by rememberSaveable(record.id) {mutableStateOf<String?>(null)}
    var resetDialog by remember(record.id) {mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    val exportLauncher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) {uri->
        val snapshot=pendingExport
        pendingExport=null
        if(uri!=null && snapshot!=null) scope.launch {
            exporting=true
            exportMessage=withContext(Dispatchers.IO) {runCatching {
                val json=JSONObject(snapshot)
                context.contentResolver.openOutputStream(uri)?.use {AltiumFootprintExport.write(it,card.optString("partNumber"),copperPads(json),snapshot)}?:error("Не вдалося відкрити файл")
                "Футпрінт експортовано. Розпакуйте ZIP і відкрийте Ohmlette.PrjScr в Altium."
            }.getOrElse {"Експорт не вдався: ${it.message}"}}
            if(exportMessage?.startsWith("Футпрінт експортовано")==true) savedUri=uri.toString()
            exporting=false
        }
    }
    Text("${geometry.optString("package","Корпус")} · вигляд зверху",style=MaterialTheme.typography.titleLarge)
    Text("мм · X праворуч · Y вгору · нуль у центрі корпусу",style=MaterialTheme.typography.bodySmall)
    val inferred=geometry.optString("basis")=="inferred"
    Text(if(geometry.optString("basis")=="manual") "Введено вручну · звірте з даташитом" else if(inferred) "Припущення AI · геометрію потрібно звірити" else "Чернетка · звірте з кресленням PDF",color=MaterialTheme.colorScheme.primary)
    if(pads.length()==0) {Text(if(geometry.optString("status")=="error") "Побудова не вдалася. Параметри компонента збережені." else "Падів немає: уточніть корпус або документ.");return}
    val items=(0 until pads.length()).map {pads.getJSONObject(it)}
    val currentPads=copperPads(geometry)
    val collisions=AltiumFootprintExport.overlaps(currentPads)
    val exportProblem=runCatching {AltiumFootprintExport.validate(currentPads)}.exceptionOrNull()?.message
    val pad=items[selected.coerceIn(items.indices)]
    FootprintCanvas(currentPads,selected,onEditSelected={editing=true}) {selected=it}
    Button(onClick={editing=true},modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) {Text("Редагувати пад ${pad.getString("number")} · розміри й координати")}
    Button(onClick={exportDialog=true},enabled=!exporting && exportProblem==null,modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) {Text(if(exporting) "Експорт…" else "Експорт футпрінта в Altium · ZIP")}
    Text(if(prefs.contains(record.id)) "Ваші правки збережені на пристрої. Відповідність даташиту ще потребує перевірки." else "Поточна геометрія не підтверджена звіркою з даташитом.",style=MaterialTheme.typography.bodySmall)
    if(exportProblem!=null) Text("Експорт недоступний: $exportProblem",color=MaterialTheme.colorScheme.error)
    else Text("Перевірка чисел, розмірів, номерів і отворів пройдена. ${currentPads.size} падів. Це не перевірка за даташитом.",style=MaterialTheme.typography.bodySmall)
    if(currentPads.none {it.number=="1"}) Text("Пада з номером 1 немає. Звірте початок нумерації з кресленням.",color=MaterialTheme.colorScheme.error)
    if(collisions.isNotEmpty()) Text("Перекриття габаритів: "+collisions.joinToString()+". Звірте ці пари перед експортом.",color=MaterialTheme.colorScheme.error)
    var showReason by remember {mutableStateOf(false)}
    if(geometry.optString("reason").isNotBlank()) {
        TextButton(onClick={showReason=!showReason}) {Text(if(showReason) "Згорнути дані креслення" else "Розміри та джерело")}
        if(showReason) Text(geometry.optString("reason"),style=MaterialTheme.typography.bodySmall)
    }
    ua.chyzhevskyi.ohmlette.TouchPicker(
        "Вибрати пад",items.map {p->p.getString("number") to "Центр X ${p.getDouble("x")} · Y ${p.getDouble("y")} мм"},
        pad.getString("number"),{number->selected=items.indexOfFirst {it.getString("number")==number}.coerceAtLeast(0)},Modifier.fillMaxWidth()
    )
    Text("Пад ${pad.getString("number")} · ${pad.getString("shape")}",style=MaterialTheme.typography.titleLarge)
    Text("X ${pad.getDouble("x")}   Y ${pad.getDouble("y")} мм\n${pad.getDouble("width")} × ${pad.getDouble("height")} мм · ${pad.getDouble("rotation")}°\nОтвір: ${pad.getDouble("drill")} мм")
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick={selected=(selected+items.size-1)%items.size},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("← Попередній пад")}
        OutlinedButton(onClick={selected=(selected+1)%items.size},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Наступний пад →")}
    }
    OutlinedButton(onClick={
        val text="number\tx_mm\ty_mm\twidth_mm\theight_mm\trotation_deg\tdrill_mm\n"+items.joinToString("\n") {p->listOf("number","x","y","width","height","rotation","drill").joinToString("\t") {p.get(it).toString()}}
        (context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("Ohmlette pads · TOP · mm",text));copied=true
    },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text(if(copied) "Координати скопійовано" else "Копіювати таблицю падів")}
    Text("ZIP → відкрити проєкт скрипта в Altium → створити пади → зберегти .PcbLib",style=MaterialTheme.typography.bodySmall)
    exportProblem?.let {Text(it,color=MaterialTheme.colorScheme.error)}
    exportMessage?.let {Text(it,style=MaterialTheme.typography.bodySmall)}
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        TextButton(onClick={exportGuide=true},modifier=Modifier.heightIn(min=48.dp)) {Text("Як відкрити в Altium")}
        savedUri?.let {uri->TextButton(onClick={
            val share=Intent(Intent.ACTION_SEND).apply {type="application/zip";putExtra(Intent.EXTRA_STREAM,Uri.parse(uri));addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);clipData=android.content.ClipData.newRawUri("Ohmlette footprint",Uri.parse(uri))}
            runCatching {context.startActivity(Intent.createChooser(share,"Поділитися футпрінтом"))}.onFailure {exportMessage="Не вдалося відкрити меню поширення"}
        },modifier=Modifier.heightIn(min=48.dp)) {Text("Поділитися")}}
    }
    if(exportDialog) AlertDialog(onDismissRequest={exportDialog=false},title={Text("Експорт в Altium")},text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("${card.optString("partNumber")} · ${geometry.optString("package")}")
        Text("Падів: ${currentPads.size} · мм · вигляд зверху")
        Text("Геометричні обмеження: ${exportProblem ?: "числа, номери, розміри й отвори допустимі"}")
        Text(if(collisions.isEmpty()) "Перекриття габаритів не виявлено." else "Перевірте перекриття габаритів: ${collisions.joinToString()}",color=if(collisions.isEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
        Text(if(currentPads.any {it.number=="1"}) "Пад 1 позначений на кресленні. Звірте його з PDF." else "Немає пада 1: звірте початок нумерації з PDF.")
        Text(if(prefs.contains(record.id)) "Буде експортовано ваші виправлення." else if(geometry.optString("basis")=="manual") "Буде експортовано введені вами розміри." else "Буде експортовано поточну геометрію AI.")
        Text("ZIP містить проєкт скрипта. В Altium він створить пади в PCB Library, яку можна зберегти як .PcbLib. Маска й паста — за правилами Altium.",style=MaterialTheme.typography.bodySmall)
    }},confirmButton={TextButton(onClick={exportDialog=false;pendingExport=geometry.toString();exportLauncher.launch(AltiumFootprintExport.fileName(card.optString("partNumber"))+"_Altium.zip")}) {Text("Зберегти ZIP")}},dismissButton={TextButton(onClick={exportDialog=false}) {Text("Скасувати")}})
    if(exportGuide) AlertDialog(onDismissRequest={exportGuide=false},title={Text("Відкрити футпрінт в Altium")},text={Text("1. Розпакуйте ZIP на ПК.\n2. В Altium відкрийте PCB Library і Ohmlette.PrjScr.\n3. Через Run Script виберіть CreateOhmletteFootprint та активуйте PCB Library.\n4. Запустіть процедуру, перевірте пади й збережіть .PcbLib.\n\nПокрокова інструкція також є у README.txt всередині ZIP.")},confirmButton={TextButton(onClick={exportGuide=false}) {Text("Зрозуміло")}})
    if(prefs.contains(record.id)) TextButton(onClick={resetDialog=true},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text(if(geometry.optString("basis")=="manual") "Повернути введені розміри" else "Повернути пади AI")}
    if(resetDialog) AlertDialog(onDismissRequest={resetDialog=false},title={Text("Скинути правки падів?")},text={Text("Збережені вами зміни геометрії буде замінено початковими розмірами цієї картки.")},confirmButton={TextButton(onClick={prefs.edit().remove(record.id).apply();revision++;onModified();resetDialog=false;copied=false;savedUri=null}) {Text("Скинути правки")}},dismissButton={TextButton(onClick={resetDialog=false}) {Text("Скасувати")}})
    geometry.optJSONArray("warnings")?.let {warnings->for(i in 0 until warnings.length()) Text(warnings.getString(i),color=MaterialTheme.colorScheme.error)}
    geometry.optJSONArray("sources")?.let {sources->for(i in 0 until sources.length()) {val source=sources.getJSONObject(i);OutlinedButton(onClick={openPage(source.getInt("page"))},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Креслення PDF · сторінка ${source.getInt("page")}")}}}
    if(editing) PadEditor(currentPads[selected.coerceIn(currentPads.indices)],currentPads.filterIndexed {i,_->i!=selected},{editing=false}) {p->
        val updated=JSONObject().put("number",p.number).put("shape",p.shape).put("x",p.x).put("y",p.y).put("width",p.width).put("height",p.height).put("rotation",p.rotation).put("drill",p.drill)
        pads.put(selected,updated);geometry.put("pads",pads)
        geometry.put("warnings",JSONArray().put("Геометрія змінена вами. Звірте розміри й нумерацію з PDF."))
        prefs.edit().putString(record.id,geometry.toString()).apply();revision++;onModified();editing=false;copied=false;savedUri=null;exportMessage=null
    }
}

private fun copperPads(geometry:JSONObject):List<CopperPad> {
    val pads=geometry.optJSONArray("pads")?:return emptyList()
    return (0 until pads.length()).map {i->val p=pads.getJSONObject(i);CopperPad(p.getString("number"),p.getString("shape"),p.getDouble("x"),p.getDouble("y"),p.getDouble("width"),p.getDouble("height"),p.getDouble("rotation"),p.getDouble("drill"))}
}
