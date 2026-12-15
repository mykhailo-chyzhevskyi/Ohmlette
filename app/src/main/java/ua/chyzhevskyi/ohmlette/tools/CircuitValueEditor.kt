package ua.chyzhevskyi.ohmlette.tools

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ua.chyzhevskyi.ohmlette.*

/** Changes the same state used by the diagram and calculation. */
@Composable internal fun CircuitValueEditor(
    title:String,value:String,unit:String,onValue:(String)->Unit,onDismiss:()->Unit,
    tolerance:String?=null,onTolerance:((String)->Unit)?=null
) {
    val error=runCatching {
        require(Engineering.parse(value)>0) {"Номінал має бути більшим за нуль"}
        if(tolerance!=null) require(Engineering.parse(tolerance)>=0 && Engineering.parse(tolerance)<100) {"Допуск: від 0 до 100%, не включно"}
    }.exceptionOrNull()?.message
    AlertDialog(onDismissRequest=onDismiss,title={Text(title)},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("Зміни одразу застосовуються до схеми й розрахунку.",style=MaterialTheme.typography.bodySmall)
            EngInput(when(unit) {"Ом"->"Опір";"Ф"->"Ємність";"Гн"->"Індуктивність";else->"Номінал"},value,unit,onValue,Modifier.fillMaxWidth())
            if(tolerance!=null && onTolerance!=null) NumberInput(ToolField("Допуск","%","1"),tolerance,onTolerance)
            if(error!=null) Text(error,color=MaterialTheme.colorScheme.error)
            Text("Можна ввести число з префіксом або вираз. Некоректний ввід не дає нового результату.",style=MaterialTheme.typography.bodySmall)
        }
    },confirmButton={TextButton(onClick=onDismiss) {Text("До схеми")}})
}
