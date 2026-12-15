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
import java.util.Locale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

fun componentTint(type:String)=when(type.lowercase(Locale.ROOT)) {
    "diode"->Color(0xFFFFAE70)
    "resistor"->Color(0xFFFFD33D)
    "capacitor"->Color(0xFF8DBAFF)
    "inductor"->Color(0xFFC4A1FF)
    "mosfet"->Color(0xFF77DCCB)
    "ic"->Color(0xFFEEA6D6)
    else->Color(0xFFB7C3D4)
}

private fun parameterName(item:JSONObject):String {
    val subscripts=mapOf('₀' to '0','₁' to '1','₂' to '2','₃' to '3','₄' to '4','₅' to '5')
    return listOf("name","symbol").joinToString(" ") {item.optString(it)}.lowercase(Locale.ROOT)
        .map {subscripts[it]?:it}.joinToString("").filter {it.isLetterOrDigit()}
}

/** Presentation ranking only. A matched name never supplies a value, unit, kind or condition. */
internal fun componentParameterFamily(item:JSONObject,type:String=""):String? {
    val name=parameterName(item)
    fun matches(vararg words:String)=words.any {name.contains(it)}
    if(type in listOf("mosfet","") ) {
        if(matches("rds","опірвідкрит","опірканал","onstateresistance","drainsourceonresistance")) return "mosfet-rds"
        if(matches("qg","зарядзатвор","gatecharge")) return "mosfet-qg"
        if(matches("vds","напругастік","напругасток","drainsourcevoltage","draintosourcevoltage")) return "mosfet-vds"
    }
    if(type in listOf("ic","") ) {
        if(matches("vin","vcc","vdd","напругаживлення","вхіднанапруга","supplyvoltage","inputvoltage")) return "ic-vin"
        if(matches("iq","струмспокою","quiescent","струмвласногоспоживання")) return "ic-iq"
        if(matches("frequency","частот","fsw")) return "ic-frequency"
    }
    return null
}

internal fun componentParameterPriority(item:JSONObject,type:String=""):Int {
    val family=componentParameterFamily(item,type)
    val rank=when(family) {
        "mosfet-rds","ic-vin"->0
        "mosfet-qg","ic-iq"->1
        "mosfet-vds","ic-frequency"->2
        else->10
    }
    // Prefer useful operating values; keep a recognized absolute limit ahead of unrelated data.
    return rank*3+when(item.optString("kind")) {"operating"->0;"absolute_maximum"->2;else->1}
}

private fun presentValue(value:String)=value.isNotBlank() && value!="не знайдено" && value!="null"

@OptIn(ExperimentalLayoutApi::class)
@Composable fun ComponentCover(record:HistoryRecord,detail:Boolean=false,enabled:Boolean=true,onClick:()->Unit={}) {
    val locale=LocalConfiguration.current.locales[0]
    val card=runCatching {JSONObject(record.resultJson)}.getOrNull()
    val type=card?.optJSONObject("classification")?.optString("type")?.lowercase(Locale.ROOT)?:"unknown"
    val tint=componentTint(type)
    val params=card?.optJSONArray("parameters")
    val identity=card?.optJSONArray("identity")?.let {entries -> (0 until entries.length()).mapNotNull {index ->
        entries.optJSONObject(index)?.optString("value")?.takeIf(::presentValue)
    }.distinct().joinToString(" · ")}.orEmpty()
    val prefs=LocalContext.current.getSharedPreferences("parameter-corrections",android.content.Context.MODE_PRIVATE)
    var correctionRevision by remember(record.id) {mutableStateOf(0)}
    DisposableEffect(prefs,record.id) {
        val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener {_,key ->
            if(key?.startsWith("${record.id}:")==true) correctionRevision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {prefs.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    val primaryParameters=remember(record.resultJson,record.id,correctionRevision,type) {
        (0 until (params?.length()?:0)).mapNotNull {index ->
            val original=params?.optJSONObject(index) ?: return@mapNotNull null
            val correction=prefs.getString("${record.id}:$index",null)?.let {runCatching {JSONObject(it)}.getOrNull()}
            (correction?:original) to (correction!=null)
        }.filter {(item,_) -> parameterUnitIssue(item.optString("name"),item.optString("unit"))==null && listOf("typ","max","min").any {presentValue(item.optString(it))}}
            .sortedBy {(item,_) -> componentParameterPriority(item,type)}
            .distinctBy {(item,_) -> componentParameterFamily(item,type)?:parameterName(item)}
            .take(if(type in listOf("mosfet","ic")) 3 else 2)
    }
    val content: @Composable ()->Unit = {
        Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(tint.copy(alpha=.12f),Color.Transparent))).padding(if(detail) 12.dp else 16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Surface(color=tint.copy(alpha=.12f),shape=MaterialTheme.shapes.large) {
                    Box(Modifier.size(if(detail) 48.dp else 56.dp).padding(7.dp)) {ToolGlyph(type,Modifier.fillMaxSize(),tint)}
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(record.resultSummary.ifBlank {when(type) {"mosfet"->"MOSFET";"ic"->"Мікросхема";else->"Компонент"}},style=MaterialTheme.typography.labelMedium,color=tint)
                    Text(record.partNumber,style=MaterialTheme.typography.titleLarge,maxLines=if(detail) Int.MAX_VALUE else 3,overflow=TextOverflow.Ellipsis)
                    if(identity.isNotEmpty()) Text(identity,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if(!detail) Text("›",style=MaterialTheme.typography.headlineMedium,color=tint)
            }
            FlowRow(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                val statusColor=if(record.reviewedAt!=null) Color(0xFF91DBB5) else MaterialTheme.colorScheme.onSurfaceVariant
                Surface(color=statusColor.copy(alpha=.12f),shape=MaterialTheme.shapes.small) {
                    Text(if(record.reviewedAt!=null) "✓ Перевірено вами" else "○ Не перевірено",Modifier.padding(horizontal=8.dp,vertical=5.dp),style=MaterialTheme.typography.labelMedium,color=statusColor)
                }
                if(!detail) Text("${params?.length()?:0} параметрів",Modifier.padding(vertical=5.dp),style=MaterialTheme.typography.labelMedium)
            }
            if(!detail) {
                primaryParameters.forEach {(item,corrected) ->
                    val absolute=item.optString("kind")=="absolute_maximum"
                    val keys=listOf("min","typ","max").filter {presentValue(item.optString(it))}
                    HorizontalDivider(color=tint.copy(alpha=.15f))
                    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                        Text(item.optString("name"),style=MaterialTheme.typography.bodyMedium)
                        FlowRow(horizontalArrangement=Arrangement.spacedBy(14.dp),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                            keys.forEach {key->Text("${key.uppercase(Locale.ROOT)} ${item.optString(key).replace('.',',')} ${item.optString("unit")}",style=MaterialTheme.typography.titleMedium,color=tint)}
                        }
                        if(absolute) Text("Абсолютна межа · не робочий режим",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.error)
                        else if(item.optString("kind")!="operating") Text("Тип характеристики не визначено",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        val conditions=item.optString("conditions").takeIf(::presentValue)
                        Text("Умови: "+(conditions?:"не вказано — звірте PDF"),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        if(corrected) Text("Ваше виправлення",style=MaterialTheme.typography.labelSmall,color=tint)
                    }
                }
                Text(SimpleDateFormat("dd.MM.yyyy · HH:mm",locale).format(Date(record.createdAt)),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Text(record.sourceSummary,style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=TextOverflow.Ellipsis,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PdfCacheStatus(record.resultJson)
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

