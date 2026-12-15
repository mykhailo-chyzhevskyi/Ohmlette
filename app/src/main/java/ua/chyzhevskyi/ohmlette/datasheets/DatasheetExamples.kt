package ua.chyzhevskyi.ohmlette.datasheets

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal data class DatasheetExample(val part:String,val group:String,val url:String,val family:Boolean)
internal val datasheetExamples=listOf(
    DatasheetExample("CRCW0603","Резистори","https://www.vishay.com/docs/20035/dcrcwe3.pdf",true),
    DatasheetExample("TNPW0805","Резистори","https://www.vishay.com/docs/28758/tnpw_e3.pdf",true),
    DatasheetExample("GRM188R71C104KA01","Конденсатори","https://search.murata.co.jp/Ceramy/image/img/A01X/G101/ENG/GRM188R71C104KA01-01.pdf",false),
    DatasheetExample("MKS 2","Конденсатори","https://www.wima.de/wp-content/uploads/media/e_WIMA_MKS_2.pdf",true),
    DatasheetExample("AO3400A","MOSFET","https://www.aosmd.com/sites/default/files/res/datasheets/AO3400A.pdf",false),
    DatasheetExample("AO3401A","MOSFET","https://www.aosmd.com/sites/default/files/res/datasheets/AO3401A.pdf",false),
    DatasheetExample("NE555","Мікросхеми","https://www.ti.com/lit/ds/symlink/ne555.pdf",false),
    DatasheetExample("LM358","Мікросхеми","https://www.ti.com/lit/ds/symlink/lm358.pdf",false),
    DatasheetExample("TPS63070","Мікросхеми","https://www.ti.com/lit/ds/symlink/tps63070.pdf",false),
    DatasheetExample("TLV755P","Мікросхеми","https://www.ti.com/lit/ds/symlink/tlv755p.pdf",true)
)
@Composable internal fun DatasheetExamples(onSelect:(DatasheetExample)->Unit,onDismiss:()->Unit) {
    AlertDialog(onDismissRequest=onDismiss,title={Text("Даташити для перевірки")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            datasheetExamples.groupBy {it.group}.forEach {(group,examples)->
                Text(group,style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.primary)
                examples.forEach {example->
                    TextButton(onClick={onSelect(example)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(example.part,style=MaterialTheme.typography.titleMedium)
                            if(example.family) Text("Сімейство · номінал/варіант треба уточнити",style=MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    },confirmButton={TextButton(onClick=onDismiss) {Text("Закрити")}})
}
