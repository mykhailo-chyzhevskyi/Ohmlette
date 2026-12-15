package ua.chyzhevskyi.ohmlette.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import ua.chyzhevskyi.ohmlette.ToolGlyph
import java.text.SimpleDateFormat
import java.util.Date
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

fun componentTint(type:String)=when(type) {"diode"->Color(0xFFFFAE70);"capacitor"->Color(0xFF8DBAFF);"inductor"->Color(0xFFC4A1FF);else->Color(0xFFFFD33D)}
@OptIn(ExperimentalLayoutApi::class)
@Composable fun ComponentCover(record:HistoryRecord,detail:Boolean=false,enabled:Boolean=true,onClick:()->Unit={}) {
    val locale=LocalConfiguration.current.locales[0]
    val card=runCatching {JSONObject(record.resultJson)}.getOrNull()
    val type=card?.optJSONObject("classification")?.optString("type")?:"unknown"
    val tint=componentTint(type)
    val params=card?.optJSONArray("parameters")
    val identity=card?.optJSONArray("identity")?.let {entries -> (0 until entries.length()).mapNotNull {index ->
        entries.optJSONObject(index)?.optString("value")?.takeIf {it.isNotBlank() && it!="не знайдено" && it!="null"}
    }.distinct().joinToString(" · ")}.orEmpty()
    if(detail) {
        val statusColor=if(record.reviewedAt!=null) Color(0xFF91DBB5) else MaterialTheme.colorScheme.onSurfaceVariant
        OutlinedCard(modifier=Modifier.fillMaxWidth(),border=BorderStroke(1.dp,tint.copy(alpha=.4f)),colors=CardDefaults.outlinedCardColors(containerColor=Color(0xFF151C25))) {
            Row(Modifier.fillMaxWidth().padding(12.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
                ToolGlyph(type,Modifier.size(32.dp),tint)
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text(record.resultSummary.uppercase(locale),style=MaterialTheme.typography.labelMedium,color=tint)
                    if(identity.isNotEmpty()) Text(identity,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Text(record.partNumber,style=MaterialTheme.typography.titleLarge)
                        Surface(color=statusColor.copy(alpha=.12f),shape=MaterialTheme.shapes.small) {
                            Text(if(record.reviewedAt!=null) "✓ Перевірено вами" else "○ Не перевірено вами",Modifier.padding(horizontal=8.dp,vertical=5.dp),style=MaterialTheme.typography.labelMedium,color=statusColor)
                        }
                    }
                }
            }
        }
        return
    }
    val prefs=LocalContext.current.getSharedPreferences("parameter-corrections",android.content.Context.MODE_PRIVATE)
    var correctionRevision by remember(record.id) {mutableStateOf(0)}
    DisposableEffect(prefs,record.id) {
        val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener {_,key ->
            if(key?.startsWith("${record.id}:")==true) correctionRevision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {prefs.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    val primaryParameters=remember(record.resultJson,record.id,correctionRevision,detail) {
        (0 until (params?.length()?:0)).mapNotNull {index ->
            val original=params?.optJSONObject(index) ?: return@mapNotNull null
            val correction=prefs.getString("${record.id}:$index",null)?.let {runCatching {JSONObject(it)}.getOrNull()}
            (correction?:original) to (correction!=null)
        }.filter {(item,_) -> listOf("typ","max","min").any {key -> item.optString(key).let {it.isNotBlank() && it!="не знайдено" && it!="null"}}}
            .sortedBy {(item,_) -> if(item.optString("kind")=="operating") 0 else 1}.take(if(detail) 2 else 1)
    }
    val content: @Composable ()->Unit = {
        Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(tint.copy(alpha=.12f),Color.Transparent))).padding(if(detail) 12.dp else 16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                Surface(color=tint.copy(alpha=.12f),shape=MaterialTheme.shapes.large) {Box(Modifier.size(if(detail) 40.dp else 48.dp).padding(12.dp)) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides tint) {ToolGlyph(type,Modifier.fillMaxSize(),tint)}
                }}
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                    Text(record.resultSummary.uppercase(locale),style=MaterialTheme.typography.labelMedium,color=tint)
                    Text(record.partNumber,style=MaterialTheme.typography.titleLarge,maxLines=2,overflow=TextOverflow.Ellipsis)
                    if(identity.isNotEmpty()) Text(identity,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if(!detail) Text("›",style=MaterialTheme.typography.headlineMedium,color=tint)
            }
            Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
                val statusColor=if(record.reviewedAt!=null) Color(0xFF91DBB5) else MaterialTheme.colorScheme.onSurfaceVariant
                Surface(color=statusColor.copy(alpha=.12f),shape=MaterialTheme.shapes.small) {Text(if(record.reviewedAt!=null) "✓ Перевірено вами" else "○ Не перевірено вами",Modifier.padding(horizontal=10.dp,vertical=7.dp),style=MaterialTheme.typography.labelMedium,color=statusColor)}
                Text("${params?.length()?:0} параметрів",Modifier.padding(vertical=7.dp),style=MaterialTheme.typography.labelMedium)
            }
            primaryParameters.forEach {(first,corrected) ->
                val key=listOf("typ","max","min").firstOrNull {first.optString(it).let {value -> value.isNotBlank() && value!="не знайдено" && value!="null"}}
                val value=key?.let {first.optString(it)}?:"—"
                HorizontalDivider(color=tint.copy(alpha=.15f))
                Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(first.optString("name"),style=MaterialTheme.typography.bodySmall)
                    Text("${value.replace('.',',')} ${first.optString("unit")} ${key?.uppercase().orEmpty()}",style=MaterialTheme.typography.titleMedium,color=tint)
                    Text(if(corrected) "Ваше виправлення" else if(first.optString("kind")=="absolute_maximum") "AI · абсолютний максимум, не робочий режим" else "AI · джерело в PDF",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text("Створено ${SimpleDateFormat("dd.MM.yyyy HH:mm",locale).format(Date(record.createdAt))}",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${if(record.sourceKind=="file") "Імпорт PDF" else "URL"} · ${record.sourceSummary}",style=MaterialTheme.typography.bodySmall,maxLines=if(detail) 4 else 2,overflow=TextOverflow.Ellipsis,color=MaterialTheme.colorScheme.onSurfaceVariant)
            PdfCacheStatus(record.resultJson)
            if(detail && record.reviewedAt!=null) Text("Перевірено вами ${SimpleDateFormat("dd.MM.yyyy HH:mm",locale).format(Date(record.reviewedAt))}",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)

        }
    }
    if(detail) OutlinedCard(modifier=Modifier.fillMaxWidth(),border=BorderStroke(1.dp,tint.copy(alpha=.4f)),colors=CardDefaults.outlinedCardColors(containerColor=Color(0xFF151C25))) {content()}
    else OutlinedCard(onClick=onClick,enabled=enabled,modifier=Modifier.fillMaxWidth(),border=BorderStroke(1.dp,tint.copy(alpha=.4f)),colors=CardDefaults.outlinedCardColors(containerColor=Color(0xFF151C25))) {content()}

}

/** Matches PdfPreviewActivity's existing private PDF cache; never downloads or modifies it. */
@Composable internal fun PdfCacheStatus(resultJson:String) {
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    var resumeRevision by remember {mutableStateOf(0)}
    DisposableEffect(owner) {
        val observer=LifecycleEventObserver {_,event -> if(event==Lifecycle.Event.ON_RESUME) resumeRevision++}
        owner.lifecycle.addObserver(observer)
        onDispose {owner.lifecycle.removeObserver(observer)}
    }
    val documentId=remember(resultJson) {runCatching {JSONObject(resultJson).optString("documentId")}.getOrDefault("")}
    val cached by produceState<Boolean?>(null,documentId,resumeRevision) {
        value=withContext(Dispatchers.IO) {
            if(!documentId.matches(Regex("[a-f0-9]{64}"))) false
            else runCatching {File(context.filesDir,"pdf/$documentId.pdf").let {it.isFile && it.length()>0}}.getOrDefault(false)
        }
    }
    Text(if(!documentId.matches(Regex("[a-f0-9]{64}"))) "PDF · некоректний документ" else when(cached) {true->"PDF · локальна копія";false->"PDF · немає локальної копії";null->"PDF · перевіряємо копію…"},style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
}

