package ua.chyzhevskyi.ohmlette.history

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import android.os.Handler
import android.os.Looper
import org.json.JSONObject

private val aiTasks=Executors.newSingleThreadExecutor()
private val aiMain=Handler(Looper.getMainLooper())
private fun postJson(endpoint:String,payload:JSONObject):JSONObject {
    val connection=URL(endpoint).openConnection() as HttpURLConnection
    try {
        connection.requestMethod="POST";connection.connectTimeout=10000;connection.readTimeout=120000
        connection.doOutput=true;connection.setRequestProperty("Content-Type","application/json; charset=utf-8")
        connection.outputStream.use {it.write(payload.toString().toByteArray(Charsets.UTF_8))}
        val code=connection.responseCode
        val text=(if(code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use {reader->val chars=CharArray(131073);var total=0;while(total<chars.size) {val n=reader.read(chars,total,chars.size-total);if(n<0)break;total+=n};require(total<=131072) {"Завелика відповідь сервера"};String(chars,0,total)}?:error("Сервер не повернув відповідь")
        val result=JSONObject(text)
        require(code in 200..299) {result.optString("error","Помилка сервера")}
        return result
    } finally {connection.disconnect()}
}

@Composable fun DocumentQuestions(record:HistoryRecord,card:JSONObject,openPage:(Int,String)->Unit) {
    val context=LocalContext.current
    val prefs=remember {context.getSharedPreferences("document-questions",Context.MODE_PRIVATE)}
    var question by rememberSaveable(record.id) {mutableStateOf("")}
    var answer by remember(record.id) {mutableStateOf(prefs.getString(record.id,null)?.let {runCatching {JSONObject(it)}.getOrNull()})}
    var busy by remember(record.id) {mutableStateOf(false)}
    var error by remember(record.id) {mutableStateOf<String?>(null)}
    val active=remember(record.id) {java.util.concurrent.atomic.AtomicBoolean(true)}
    DisposableEffect(record.id) {active.set(true);onDispose {active.set(false)}}
    HorizontalDivider()
    Text("Запитання до даташита",style=MaterialTheme.typography.titleLarge)
    Text("Відповідь лише за цим PDF. Інженерний висновок показується окремо.",style=MaterialTheme.typography.bodySmall)
    OutlinedTextField(question,{question=it},label={Text("Що потрібно з’ясувати?")},enabled=!busy,modifier=Modifier.fillMaxWidth(),maxLines=5)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick={question="Які абсолютні максимуми для цього артикула?"},enabled=!busy,modifier=Modifier.weight(1f).heightIn(min=48.dp),contentPadding=PaddingValues(horizontal=8.dp)) {Text("Граничні режими",style=MaterialTheme.typography.labelMedium)}
        OutlinedButton(onClick={question="За яких умов виміряні основні параметри цього артикула?"},enabled=!busy,modifier=Modifier.weight(1f).heightIn(min=48.dp),contentPadding=PaddingValues(horizontal=8.dp)) {Text("Умови вимірювань",style=MaterialTheme.typography.labelMedium)}
    }
    Button(onClick={
        busy=true;error=null
        val text=question.trim()
        val base=context.getSharedPreferences("backend",Context.MODE_PRIVATE).getString("url","http://10.0.2.2:8000")!!.trimEnd('/')
        aiTasks.execute {
            val result=runCatching {postJson("$base/v1/questions",JSONObject().put("documentId",card.getString("documentId")).put("partNumber",record.partNumber).put("question",text))}
            aiMain.post {if(active.get()) {busy=false;result.onSuccess {
                answer=it.put("question",text);prefs.edit().putString(record.id,answer.toString()).apply()
            }.onFailure {error=it.message?:"Не вдалося з’єднатися із сервером"}}}
        }
    },modifier=Modifier.fillMaxWidth().heightIn(min=56.dp),enabled=!busy && question.trim().length in 1..2000 && card.optBoolean("partFound")) {Text("Запитати AI")}
    if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    error?.let {Text(it,color=MaterialTheme.colorScheme.error)}
    answer?.let {result->
        OutlinedCard(Modifier.fillMaxWidth()) {Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(result.optString("question"),style=MaterialTheme.typography.titleMedium)
            Text(result.optString("answer"))
            if(result.optString("inference").isNotBlank()) {
                Text("Висновок AI · перевірте",color=MaterialTheme.colorScheme.primary)
                Text(result.optString("inference"))
            }
            val sources=result.optJSONArray("sources")
            if(sources!=null) for(i in 0 until sources.length()) {
                val source=sources.getJSONObject(i)
                Text(source.getString("quote"),style=MaterialTheme.typography.bodySmall)
                TextButton(onClick={openPage(source.getInt("page"),source.getString("quote"))}) {Text("PDF · сторінка ${source.getInt("page")}")}
            }
            Text("Остання відповідь збережена на пристрої. Це неперевірені дані AI.",style=MaterialTheme.typography.bodySmall)
        }}
    }
}
