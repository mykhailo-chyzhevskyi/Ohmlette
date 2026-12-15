package ua.chyzhevskyi.ohmlette.history

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun PadEditor(pad:CopperPad,others:List<CopperPad>,onDismiss:()->Unit,onSave:(CopperPad)->Unit) {
    var fields by rememberSaveable(pad) {mutableStateOf(mapOf("number" to pad.number,"x" to pad.x.toString(),"y" to pad.y.toString(),"width" to pad.width.toString(),"height" to pad.height.toString(),"rotation" to pad.rotation.toString(),"drill" to pad.drill.toString()))}
    var shape by rememberSaveable(pad) {mutableStateOf(pad.shape)}
    var tried by rememberSaveable(pad) {mutableStateOf(false)}
    val errors=mutableMapOf<String,String>()
    val values=fields.filterKeys {it!="number"}.mapValues {it.value.replace(',','.').toDoubleOrNull()}
    if(!fields.getValue("number").matches(Regex("[A-Za-z0-9_+.-]{1,32}"))) errors["number"]="Введіть номер: латинські літери, цифри або _ + . -"
    else if(others.any {it.number==fields.getValue("number")}) errors["number"]="Такий номер уже є"
    for((key,value) in values) if(value==null || !value.isFinite() || abs(value)>1000) errors[key]="Введіть число від −1000 до 1000"
    for(key in listOf("width","height")) if((values[key]?:0.0)<=0) errors[key]="Розмір має бути більшим за 0"
    val width=values["width"]?:0.0
    val height=if(shape=="circle") width else values["height"]?:0.0
    if(shape=="circle") errors.remove("height")
    val drill=values["drill"]
    if(drill!=null && (drill<0 || (width>0 && height>0 && drill>=min(width,height)))) errors["drill"]="Отвір: від 0 до ${min(width,height)} мм, не включно"
    val candidate=if(errors.isEmpty()) CopperPad(fields.getValue("number"),shape,values.getValue("x")!!,values.getValue("y")!!,width,height,values.getValue("rotation")!!,drill!!) else null
    val overlaps=candidate?.let {AltiumFootprintExport.overlaps(others+it).filter {pair->pair.split(" ↔ ").contains(it.number)}}.orEmpty()
    ModalBottomSheet(onDismissRequest=onDismiss,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.9f).imePadding().verticalScroll(rememberScrollState()).padding(horizontal=20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("Пад ${pad.number}",style=MaterialTheme.typography.headlineSmall)
            Text("мм · вигляд зверху · X праворуч, Y вгору",style=MaterialTheme.typography.bodySmall)
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                listOf("rect" to "Прямокутник","oval" to "Овал","circle" to "Коло").forEach {(value,label)->
                    FilterChip(selected=shape==value,onClick={shape=value},label={Text(label)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp))
                }
            }
            @Composable fun field(key:String,label:String,modifier:Modifier=Modifier) {
                OutlinedTextField(fields.getValue(key),{fields=fields+(key to it)},label={Text(label)},singleLine=true,modifier=modifier,
                    keyboardOptions=KeyboardOptions(keyboardType=if(key=="number") KeyboardType.Ascii else KeyboardType.Decimal),
                    isError=tried && errors.containsKey(key),supportingText={if(tried) errors[key]?.let {Text(it)}})
            }
            field("number","Номер",Modifier.fillMaxWidth())
            field("x","Центр X, мм · праворуч +",Modifier.fillMaxWidth())
            field("y","Центр Y, мм · вгору +",Modifier.fillMaxWidth())
            if(shape=="circle") field("width","Діаметр, мм",Modifier.fillMaxWidth())
            else {
                field("width","Розмір по локальній X, мм",Modifier.fillMaxWidth())
                field("height","Розмір по локальній Y, мм",Modifier.fillMaxWidth())
            }
            field("rotation","Поворот проти годинника, °",Modifier.fillMaxWidth())
            field("drill","Діаметр отвору, мм",Modifier.fillMaxWidth())
            Text("Розміри X/Y задаються до повороту. Отвір 0 — SMD; більше 0 — наскрізний пад. Після зміни звірте геометрію з кресленням.",style=MaterialTheme.typography.bodySmall)
            if(overlaps.isNotEmpty()) Text("Після зміни перекриватимуться габарити: ${overlaps.joinToString()}. Експорт буде недоступний до виправлення.",color=MaterialTheme.colorScheme.error)
            Button(onClick={
                tried=true
                if(errors.isEmpty()) onSave(CopperPad(fields.getValue("number"),shape,values.getValue("x")!!,values.getValue("y")!!,width,height,values.getValue("rotation")!!,drill!!))
            },modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) {Text("Зберегти пад")}
            TextButton(onClick=onDismiss,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Скасувати")}
            Spacer(Modifier.height(20.dp))
        }
    }
}
