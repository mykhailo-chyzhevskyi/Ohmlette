package ua.chyzhevskyi.ohmlette.tools

import androidx.compose.runtime.Composable
import ua.chyzhevskyi.ohmlette.*
val legacyTools=listOf(WorkbenchTool("units","Інженерні одиниці","Префікси й одиниці","Загальне","units"),WorkbenchTool("resistors","Стандартні номінали","R / C · E6, E12, E24, E48, E96","Компоненти","resistors"))+quickTools.filter {it.id!="rc"}.map {WorkbenchTool(it.id,it.title,it.description,if(it.id=="caps") "Компоненти" else "Сигнали",it.id)}
val allWorkbenchTools=(workbenchTools+legacyTools).distinctBy {it.id}
val workbenchRoutes=allWorkbenchTools.map {it.id}.toSet()
@Composable fun WorkbenchScreen(id:String) {
    when(id) {
        "calculator"->CalculatorScreen()
        "markings"->MarkingScreen()
        "network"->NetworkScreen()
        "filters"->FilterScreen()
        "ntc-table"->ThermistorTableScreen()
        "manual-pads"->ManualPadsScreen()
        "units"->MobileUnits()
        "resistors"->MobileResistors()
        else->{val tool=workbenchTools.find {it.id==id};if(tool!=null) FormToolScreen(tool) else QuickToolScreen(quickTools.first {it.id==id})}
    }
}
