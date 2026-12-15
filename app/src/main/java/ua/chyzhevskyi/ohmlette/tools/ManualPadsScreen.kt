package ua.chyzhevskyi.ohmlette.tools

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import ua.chyzhevskyi.ohmlette.Engineering
import ua.chyzhevskyi.ohmlette.history.*
import ua.chyzhevskyi.ohmlette.calculations.pcb.PadLayout
import java.security.MessageDigest
import kotlin.math.floor

@Composable fun ManualPadsScreen() {
    var name by rememberSaveable {mutableStateOf("MANUAL_SOIC8")}
    var rows by rememberSaveable {mutableStateOf("Два ряди")}
    var count by rememberSaveable {mutableStateOf("4")}
    var pitch by rememberSaveable {mutableStateOf("1.27")}
    var span by rememberSaveable {mutableStateOf("5.4")}
    var width by rememberSaveable {mutableStateOf("1.5")}
    var height by rememberSaveable {mutableStateOf("0.6")}
    var exposed by rememberSaveable {mutableStateOf(false)}
    var ep by rememberSaveable {mutableStateOf("2.5")}
    Text("Футпрінт за вашими розмірами",style=MaterialTheme.typography.titleLarge)
    Text("Перегляньте геометрію, виберіть пад для точних правок і експортуйте поточний результат в Altium.",style=MaterialTheme.typography.bodyMedium)
    DetailDisclosure("Розташування й початкові розміри") {
    Text("Зміна початкових розмірів створює інший варіант. Індивідуальні правки падів збережені для попереднього набору; повернення тих самих параметрів відновить їх.",style=MaterialTheme.typography.bodySmall)
    OutlinedTextField(name,{name=it},label={Text("Назва футпрінта")},modifier=Modifier.fillMaxWidth(),singleLine=true)
    ua.chyzhevskyi.ohmlette.TouchPicker("Розташування",listOf("Один ряд" to "Роз’єм / контакти","Два ряди" to "SOIC / два контакти","Чотири ряди" to "QFP / QFN"),rows,{rows=it},Modifier.fillMaxWidth())
    Text("Розміри задаються в міліметрах. Це ваші геометричні дані; автоматичний розрахунок технологічних запасів IPC не застосовується.",style=MaterialTheme.typography.bodySmall)
    NumberInput(ToolField("Падів у ряду","шт","4"),count,{count=it},Modifier.fillMaxWidth())
    NumberInput(ToolField("Крок між центрами падів","мм","1.27"),pitch,{pitch=it},Modifier.fillMaxWidth())
    if(rows!="Один ряд") NumberInput(ToolField("Відстань між центрами рядів","мм","5.4"),span,{span=it})
    NumberInput(ToolField("Розмір пада по локальній X","мм","1.5"),width,{width=it},Modifier.fillMaxWidth())
    NumberInput(ToolField("Розмір пада по локальній Y","мм","0.6"),height,{height=it},Modifier.fillMaxWidth())
    if(rows=="Чотири ряди") {
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {Switch(exposed,{exposed=it});Text("Центральний майданчик")}
        if(exposed) NumberInput(ToolField("Сторона центрального пада","мм","2.5"),ep,{ep=it})
    }
    }
    val result=runCatching {
        val n=Engineering.parse(count);require(n==floor(n) && n in 1.0..(if(rows=="Чотири ряди") 63.0 else 128.0)) {"Кількість має бути цілою: 1…${if(rows=="Чотири ряди") 63 else 128}"}
        val p=Engineering.parse(pitch);val d=if(rows=="Один ряд") 1.0 else Engineering.parse(span);val w=Engineering.parse(width);val h=Engineering.parse(height)
        if(rows=="Чотири ряди") {
            require(listOf(p,d,w,h).all {it>0}) {"Розміри мають бути додатними"}
            val pads=mutableListOf<CopperPad>()
            repeat(n.toInt()) {i->val x=-(n-1)*p/2+i*p
                pads.add(CopperPad((i+1).toString(),"rect",-d/2,-x,w,h,0.0,0.0))
                pads.add(CopperPad((n.toInt()+i+1).toString(),"rect",x,-d/2,w,h,90.0,0.0))
                pads.add(CopperPad((2*n.toInt()+i+1).toString(),"rect",d/2,x,w,h,0.0,0.0))
                pads.add(CopperPad((3*n.toInt()+i+1).toString(),"rect",-x,d/2,w,h,90.0,0.0))
            }
            if(exposed) {val e=Engineering.parse(ep);require(e>0);pads.add(CopperPad((4*n.toInt()+1).toString(),"rect",0.0,0.0,e,e,0.0,0.0))}
            pads.sortedBy {it.number.toInt()}
        } else PadLayout.rows(n.toInt(),p,d,w,h,rows=="Два ряди")
    }
    result.onSuccess {pads->
        val geometry=JSONObject().put("package",rows).put("basis","manual").put("status","unverified").put("units","mm").put("view","top").put("yAxis","up").put("reason","Пад 1 позначений трикутником. Перевірте нумерацію за видом зверху в даташиті.").put("sources",JSONArray()).put("warnings",JSONArray()).put("pads",JSONArray(pads.map {p->JSONObject().put("number",p.number).put("shape",p.shape).put("x",p.x).put("y",p.y).put("width",p.width).put("height",p.height).put("rotation",p.rotation).put("drill",p.drill)}))
        val card=JSONObject().put("partNumber",name).put("footprint",geometry)
        val id="manual-"+MessageDigest.getInstance("SHA-256").digest(card.toString().toByteArray()).joinToString("") {"%02x".format(it)}
        key(id) {FootprintPanel(HistoryRecord(id,0,name,"manual","Введено вручну","",card.toString()),card,{},{})}
    }.onFailure {Text(it.message?:"Перевірте розміри",color=MaterialTheme.colorScheme.error)}
}
