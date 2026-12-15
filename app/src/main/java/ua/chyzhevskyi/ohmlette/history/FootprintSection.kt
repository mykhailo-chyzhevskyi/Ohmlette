package ua.chyzhevskyi.ohmlette.history

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable fun FootprintSection(record:HistoryRecord,card:JSONObject,viewModel:HistoryViewModel,onModified:()->Unit,openPage:(Int)->Unit) {
    val context=LocalContext.current
    val prefs=context.getSharedPreferences("pad-generated",0)
    val job=viewModel.padJobs[record.id]
    val generated=job?.result?:prefs.getString(record.id,null)
    val busy=job?.busy==true
    val error=job?.error
    val effective=remember(card.toString(),generated) {JSONObject(card.toString()).apply {generated?.let {put("footprint",JSONObject(it))}}}
    var updates by remember(record.id) {mutableStateOf(0)}
    val manual=remember(record.id,updates) {context.getSharedPreferences("pad-corrections",0).contains(record.id)}
    val footprint=effective.optJSONObject("footprint")
    val hasGeometry=(footprint?.optJSONArray("pads")?.length()?:0)>0
    @Composable fun generationControl() {
        Button(onClick={
        viewModel.generatePads(record.id,card.getString("documentId"),card.getString("partNumber"))
    },enabled=!busy && !manual,modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) {Text(if(busy) "AI читає креслення…" else if((footprint?.optJSONArray("pads")?.length()?:0) > 0) "Створити пади заново" else "Створити пади з PDF")}
    if(busy) {LinearProgressIndicator(Modifier.fillMaxWidth());Text("Читаємо розміри й нумерацію, рахуємо координати та перевіряємо геометрію. Це може тривати кілька хвилин.",style=MaterialTheme.typography.bodySmall)}
    }
    if(!hasGeometry) {Text("Футпрінт · лише пади",style=MaterialTheme.typography.titleLarge);generationControl()}
    if(manual) Text("Збережено ваші правки. Щоб повторити AI-аналіз, спочатку поверніть початкові пади нижче.",style=MaterialTheme.typography.bodySmall)
    error?.let {Text(it,color=MaterialTheme.colorScheme.error)}
    if(footprint!=null) key(generated) {FootprintPanel(record,effective,{updates++;onModified()},openPage)}
    else Text("AI прочитає креслення в збереженому PDF. У неоднозначному корпусі або без потрібних розмірів попросить уточнення.")
    if(hasGeometry) generationControl()
}
