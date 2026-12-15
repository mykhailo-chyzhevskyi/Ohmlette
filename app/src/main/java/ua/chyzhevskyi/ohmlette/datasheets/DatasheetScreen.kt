package ua.chyzhevskyi.ohmlette.datasheets

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ua.chyzhevskyi.ohmlette.ToolGlyph
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import ua.chyzhevskyi.ohmlette.history.HistoryViewModel
import ua.chyzhevskyi.ohmlette.history.CardValidator
import ua.chyzhevskyi.ohmlette.datasheets.health.presentation.*

private val requests = Executors.newSingleThreadExecutor()
private val main = Handler(Looper.getMainLooper())
private const val LIMIT = 15 * 1024 * 1024

private fun createCard(endpoint: String, part: String, link: String, file: Uri?, context: Context, force: Boolean): JSONObject {
    val url = URL(endpoint.trim().trimEnd('/') + "/v1/cards")
    require(url.protocol in listOf("http", "https") && url.host.isNotBlank()) { "Перевірте адресу backend" }
    val payload = JSONObject().put("partNumber", part.trim()).put("forceRefresh",force)
    if (file != null) {
        val bytes = try {context.contentResolver.openInputStream(file)?.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while(true) {
                val count = input.read(buffer)
                if(count < 0) break
                if(output.size()+count>LIMIT) throw AnalysisUiException("PDF завеликий. Оберіть файл до 15 МіБ.")
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: throw AnalysisUiException("Не вдалося відкрити PDF. Оберіть файл повторно.")
        } catch(_:java.io.IOException) {throw AnalysisUiException("Не вдалося прочитати вибраний PDF. Оберіть локальний файл повторно.")}
        if(bytes.isEmpty()) throw AnalysisUiException("Вибраний PDF порожній. Оберіть інший файл.")
        payload.put("pdfBase64", Base64.encodeToString(bytes, Base64.NO_WRAP))
    } else payload.put("url", link.trim())
    val connection = url.openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "POST"
        connection.connectTimeout = 10000
        connection.readTimeout = 300000
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val body = (if(code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() } ?: error("Порожня відповідь")
        if(code !in 200..299) throw AnalysisUiException(analysisHttpMessage(code,runCatching {JSONObject(body).optString("error")}.getOrDefault("")))
        val result = JSONObject(body)
        CardValidator.validate(result, part)
        return result
    } finally { connection.disconnect() }
}

@Composable fun DatasheetScreen(history: HistoryViewModel, health: HealthViewModel, openCard: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("backend", Context.MODE_PRIVATE) }
    val previous=remember {AnalysisSession.draft?:AnalysisSession.request}
    var endpoint by rememberSaveable { mutableStateOf(previous?.endpoint ?: prefs.getString("url", "http://10.0.2.2:8000")!!) }
    var link by rememberSaveable { mutableStateOf(previous?.link ?: "") }
    var part by rememberSaveable { mutableStateOf(previous?.part ?: "") }
    var useLink by rememberSaveable {mutableStateOf(previous?.useLink ?: false)}
    var fileName by rememberSaveable {mutableStateOf(previous?.fileName ?: "PDF не обрано")}
    var fileUri by rememberSaveable {mutableStateOf(previous?.fileUri)}
    val file=fileUri?.let {Uri.parse(it)}
    var busy by AnalysisSession.busy
    var error by AnalysisSession.error
    var card by AnalysisSession.card
    var savedId by AnalysisSession.savedId
    var saving by AnalysisSession.saving
    var selectedParameters by AnalysisSession.selectedParameters
    var selectedAttributes by AnalysisSession.selectedAttributes
    var force by rememberSaveable {mutableStateOf(previous?.force ?: false)}
    var connectionExpanded by rememberSaveable { mutableStateOf(false) }
    var addressDialog by rememberSaveable {mutableStateOf(false)}
    var addressDraft by rememberSaveable {mutableStateOf("")}
    val editAddress:()->Unit={addressDraft=endpoint;addressDialog=true}
    var examplesOpen by rememberSaveable {mutableStateOf(false)}
    val checking = health.state is HealthUiState.Loading
    SideEffect {AnalysisSession.draft=AnalysisRequest(endpoint,part,link,fileUri,fileName,useLink,force)}
    LaunchedEffect(endpoint) {health.endpointChanged(endpoint)}
    val inputIssue=analysisInputIssue(endpoint,part,useLink,link,file!=null)
    var alive by remember { mutableStateOf(true) }
    DisposableEffect(Unit) { alive = true; onDispose { alive = false } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) {
            runCatching {context.contentResolver.takePersistableUriPermission(uri,android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)}
            fileUri=uri.toString();fileName="Обраний PDF";card=null;savedId=null;error=null;useLink=false
            requests.execute {
                val name=runCatching {context.contentResolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),null,null,null)?.use {if(it.moveToFirst()) it.getString(0) else "Даташит.pdf"}}.getOrNull()?:"Даташит.pdf"
                main.post {if(alive && fileUri==uri.toString()) fileName=name}
            }
        }
    }
    if(examplesOpen) DatasheetExamples(onSelect={example->
        part=example.part;link=example.url;useLink=true;card=null;savedId=null;error=null;examplesOpen=false
    },onDismiss={examplesOpen=false})
    val pending=card
    if(pending!=null && savedId==null) {
        if(busy) {LinearProgressIndicator(Modifier.fillMaxWidth());Text("Зберігаємо картку…")}
        error?.let {Text(it,color=MaterialTheme.colorScheme.error)}
        AnalysisSession.request?.let {request->Text(if(request.useLink) CardValidator.sourceSummary(false,request.link) else request.fileName,style=MaterialTheme.typography.bodySmall)}
        CardSelectionPreview(pending,selectedParameters,selectedAttributes,!busy,{selectedParameters=it},{selectedAttributes=it},onSave={
            val request=AnalysisSession.request
            if(request==null) {error="Джерело запиту втрачено. Повторіть аналіз."}
            else if(AnalysisSession.gate.tryStart()) {
                val chosenParameters=selectedParameters.toSet()
                val chosenAttributes=selectedAttributes.toSet()
                busy=true;saving=true;error=null
                requests.execute {
                    val outcome=runCatching {history.recordSuccess(request.part,request.fileUri!=null,request.link,selectedAnalysisCard(pending,chosenParameters,chosenAttributes))}
                    main.post {
                        busy=false;saving=false;AnalysisSession.gate.finish()
                        outcome.onSuccess {id->savedId=id;if(alive) openCard(id)}.onFailure {error="Не вдалося зберегти картку. Вибір залишився — спробуйте ще раз."}
                    }
                }
            }
        },onDiscard={card=null;savedId=null;error=null;selectedParameters=emptySet();selectedAttributes=emptySet()})
        return
    }
    TextButton(onClick={examplesOpen=true},enabled=!busy,modifier=Modifier.heightIn(min=48.dp)) {Text("Приклади · 10 компонентів")}
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
        Column {Text("PDF + артикул → картка з джерелами",style=MaterialTheme.typography.bodyMedium)}
    }
    if(savedId!=null && card!=null && !busy) {
        Text("Збережено в «Картки»",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
        Button(onClick={savedId?.let(openCard)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Відкрити картку")}
    }
    Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        FilterChip(!useLink,{useLink=false;card=null;error=null},label={Text("↑ PDF-файл")},modifier=Modifier.weight(1f).heightIn(min=54.dp),enabled=!busy)
        FilterChip(useLink,{useLink=true;card=null;error=null},label={Text("↗ Посилання")},modifier=Modifier.weight(1f).heightIn(min=54.dp),enabled=!busy)
    }
    Text("1  Додайте даташит",style=MaterialTheme.typography.titleMedium)
    if(useLink) OutlinedTextField(link,{link=it;card=null;savedId=null;error=null},label={Text("Посилання на PDF")},placeholder={Text("https://manufacturer.com/…pdf")},enabled=!busy,modifier=Modifier.fillMaxWidth(),maxLines=3,keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Uri,imeAction=androidx.compose.ui.text.input.ImeAction.Next))
    else OutlinedCard(onClick={picker.launch(arrayOf("application/pdf"))},enabled=!busy,modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp),horizontalAlignment=androidx.compose.ui.Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)) {

            Text(if(file==null) "Обрати PDF" else fileName,style=MaterialTheme.typography.titleMedium)
            Text(if(file==null) "Текстовий PDF · до 15 МіБ" else "Натисніть, щоб замінити",style=MaterialTheme.typography.bodySmall)
        }
    }
    Text("2  Вкажіть компонент",style=MaterialTheme.typography.titleMedium)
    val focus=androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard=androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    OutlinedTextField(part,{part=it;card=null;savedId=null;error=null},label={Text("Точний артикул")},placeholder={Text("Наприклад BZX84C2V4LT1G")},supportingText={Text("Вкажіть суфікс: у PDF може бути сімейство.")},enabled=!busy,singleLine=true,modifier=Modifier.fillMaxWidth(),keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Ascii,imeAction=androidx.compose.ui.text.input.ImeAction.Done),keyboardActions=androidx.compose.foundation.text.KeyboardActions(onDone={focus.clearFocus();keyboard?.hide()}))
    if(useLink && link=="https://www.onsemi.com/pdf/datasheet/bzx84c2v4lt1-d.pdf") Text("Навчальний PDF onsemi. Надсилання — кнопкою «Аналізувати PDF».",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.primary)
    Text("PDF надсилається Google Gemini. Звірте дані з PDF.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    HealthPanel(endpoint,busy,health,editAddress)
    if(health.state is HealthUiState.Idle) Text("Сервер ще не перевірено. Перевірте перед аналізом.",style=MaterialTheme.typography.bodySmall)
    if(health.state is HealthUiState.Success) Text("Сервер доступний. Готовність AI перевіриться під час аналізу.",style=MaterialTheme.typography.bodySmall)
    val disabledReason=when {busy->"Запит триває. Перехід між розділами його не повторить.";checking->"Перевіряємо сервер…";else->inputIssue}
    disabledReason?.let {Text(it,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
    Button(onClick = {
        if(!AnalysisSession.gate.tryStart()) return@Button
        busy = true; saving=false; error = null; card = null; savedId=null
        val refresh=force
        val address = endpoint; val number = part; val source = link; val chosen = if(useLink) null else file
        AnalysisSession.request=AnalysisRequest(address,number,source,chosen?.toString(),fileName,useLink,refresh)
        val applicationContext=context.applicationContext
        prefs.edit().putString("url", address).apply()
        requests.execute {
            val outcome = runCatching {
                createCard(address, number, source, chosen, applicationContext,refresh)
            }
            main.post {
                busy = false
                AnalysisSession.gate.finish()
                outcome.onSuccess { result -> card = result; selectedParameters=(0 until (result.optJSONArray("parameters")?.length()?:0)).toSet();selectedAttributes=(0 until (result.optJSONArray("attributes")?.length()?:0)).toSet() }.onFailure { error = analysisErrorMessage(it); if(alive && it is java.io.IOException) connectionExpanded=true }
            }
        }
    }, modifier=Modifier.fillMaxWidth().heightIn(min=58.dp), enabled = !busy && !checking && inputIssue==null) { Text(if(busy) "Аналізую даташит…" else "✦ Аналізувати PDF") }
    if(busy) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Передавання PDF → аналіз → вибір даних…"); Text("Запит продовжиться між вкладками. Після аналізу оберіть дані й збережіть картку. Після закриття процесу відстеження не відновиться.",style=MaterialTheme.typography.bodySmall) }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    if(error!=null && health.state !is HealthUiState.Error) TextButton(onClick=editAddress,enabled=!busy) {Text("Змінити адресу")}
    card?.let { result ->
        Text(if(result.optBoolean("cacheHit")) "Готово · з кешу" else "Готово · збережено в «Картки»",color=MaterialTheme.colorScheme.primary)
        val candidates=result.optJSONArray("partCandidates")
        if(candidates!=null && candidates.length()>0) {
            Text("Артикул не знайдено. Схожі:")
            for(i in 0 until candidates.length()) OutlinedButton(onClick={part=candidates.getString(i);card=null;savedId=null},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text(candidates.getString(i))}
        }
        val id=savedId
        if(id!=null) {
            Text("${result.getString("partNumber")} · ${result.getJSONObject("classification").getString("label")}",style=MaterialTheme.typography.titleMedium)
            AnalysisSession.request?.let {request->Text(if(request.useLink) CardValidator.sourceSummary(false,request.link) else request.fileName,style=MaterialTheme.typography.bodySmall)}
        }

    }
    TextButton(onClick={connectionExpanded=!connectionExpanded},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text(if(connectionExpanded) "Згорнути ⌃" else "Підключення й аналіз ⌄")}
    if(connectionExpanded) OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(endpoint,{endpoint=it;card=null;health.endpointChanged(it)},label={Text("Адреса сервера")},isError=analysisEndpointIssue(endpoint)!=null,supportingText={analysisEndpointIssue(endpoint)?.let {Text(it)}},enabled=!busy && !checking,modifier=Modifier.fillMaxWidth())
            Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {Switch(force,{force=it},enabled=!busy);Text("Повторний аналіз без кешу",Modifier.padding(start=12.dp))}
            Button(onClick={if(analysisEndpointIssue(endpoint)==null) {prefs.edit().putString("url",endpoint.trim().trimEnd('/')).apply();connectionExpanded=false}},modifier=Modifier.fillMaxWidth().heightIn(min=52.dp),enabled=!busy && !checking && analysisEndpointIssue(endpoint)==null) {Text("Зберегти")}
        }
    }
    if(!busy && card==null) TextButton(onClick={useLink=true;link="https://www.onsemi.com/pdf/datasheet/bzx84c2v4lt1-d.pdf";part="BZX84C2V4LT1G";error=null;savedId=null},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Навчальний приклад")}
    if(addressDialog) AlertDialog(
        onDismissRequest={addressDialog=false},
        title={Text("Адреса сервера")},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("HTTP(S)-адреса без логіна, пароля й параметрів.",style=MaterialTheme.typography.bodySmall)
            OutlinedTextField(addressDraft,{addressDraft=it},label={Text("Адреса сервера")},isError=analysisEndpointIssue(addressDraft)!=null,supportingText={analysisEndpointIssue(addressDraft)?.let {Text(it)}},singleLine=true,modifier=Modifier.fillMaxWidth(),keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Uri))
        }},
        confirmButton={TextButton(onClick={
            if(analysisEndpointIssue(addressDraft)!=null) return@TextButton
            endpoint=addressDraft.trim().trimEnd('/');card=null;error=null
            prefs.edit().putString("url",endpoint).apply()
            health.endpointChanged(endpoint);health.check(endpoint);addressDialog=false
        },enabled=!busy && !checking && analysisEndpointIssue(addressDraft)==null) {Text("Зберегти й перевірити")}},
        dismissButton={TextButton(onClick={addressDialog=false}) {Text("Скасувати")}}
    )
}

