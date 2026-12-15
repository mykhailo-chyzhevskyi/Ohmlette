package ua.chyzhevskyi.ohmlette

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.*

data class QuickTool(val id:String,val title:String,val description:String,val fields:List<Pair<String,String>>,val formula:String)
val quickTools=listOf(
    QuickTool("caps","З’єднання конденсаторів","Послідовно й паралельно",listOf("Ємності, Ф · через пробіл" to "100n 220n 1u"),"Паралельно: C = ΣCᵢ. Послідовно: C = 1 / Σ(1/Cᵢ)."),
    QuickTool("rc","Заряд і розряд RC","Напруга через заданий час",listOf("Опір, Ом" to "10k","Ємність, Ф" to "100u","Напруга джерела, В" to "5","Час, с" to "1"),"τ = RC; заряд від 0: V = Vₛ(1 − exp(−t/τ)); розряд від Vₛ: V = Vₛ exp(−t/τ). Ідеальна RC-ланка."),
    QuickTool("reactance","Реактивний опір","Xc, Xl і резонанс LC",listOf("Частота, Гц" to "1k","Ємність, Ф" to "100n","Індуктивність, Гн" to "10m"),"Xc = 1/(2πfC); Xl = 2πfL; f₀ = 1/(2π√LC). Ідеальні компоненти без паразитних параметрів."),
    QuickTool("energy","Енергія C та L","Запас енергії конденсатора й котушки",listOf("Ємність, Ф" to "1000u","Напруга, В" to "12","Індуктивність, Гн" to "10m","Струм, А" to "2"),"Ec = CV²/2; El = LI²/2. Для котушки зі сталою індуктивністю."),
    QuickTool("period","Частота, період і фаза","Перерахунки для осцилографа",listOf("Частота, Гц" to "1k","Затримка, с" to "250u","Період для зворотного перерахунку, с" to "1m"),"T = 1/f; f = 1/T; φ = 360° × f × Δt. Фаза показана без зведення до 360°.")
)

object QuickMath {
    fun calculate(id:String,v:List<Double>):List<Pair<String,Double>> {
        require(v.all {it.isFinite() && it>=0}) {"Значення мають бути скінченними й невід’ємними"}
        fun positive(vararg indices:Int) {require(indices.all {v[it]>0}) {"Опір, ємність, індуктивність, частота й період мають бути більші за нуль"}}
        val result=when(id) {
            "caps"->{require(v.isNotEmpty() && v.all {it>0}) {"Вкажіть додатні ємності"};listOf("Паралельно, Ф" to v.sum(),"Послідовно, Ф" to 1/v.sumOf {1/it})}
            "rc"->{positive(0,1);val tau=v[0]*v[1];listOf("Стала часу τ, с" to tau,"Заряд: напруга, В" to v[2]*(-expm1(-v[3]/tau)),"Розряд: напруга, В" to v[2]*exp(-v[3]/tau))}
            "reactance"->{positive(0,1,2);listOf("Xc, Ом" to 1/(2*PI*v[0]*v[1]),"Xl, Ом" to 2*PI*v[0]*v[2],"Резонанс f₀, Гц" to 1/(2*PI*sqrt(v[1]*v[2])))}
            "energy"->{positive(0,2);listOf("Конденсатор, Дж" to v[0]*v[1].pow(2)/2,"Котушка, Дж" to v[2]*v[3].pow(2)/2)}
            "period"->{positive(0,2);listOf("Період із частоти, с" to 1/v[0],"Фаза затримки, °" to 360*v[0]*v[1],"Частота з періоду, Гц" to 1/v[2])}
            else->error("Невідомий інструмент")
        }
        require(result.all {it.second.isFinite()}) {"Значення виходять за діапазон обчислень"}
        return result
    }
}

@Composable fun QuickToolScreen(tool:QuickTool) {
    var inputs by rememberSaveable(tool.id) {mutableStateOf(tool.fields.map {it.second})}
    var capacitors by rememberSaveable {mutableStateOf(listOf("100n","220n","1u"))}
    var parallel by rememberSaveable {mutableStateOf(true)}
    var discharge by rememberSaveable {mutableStateOf(false)}
    fun update(index:Int,value:String) {inputs=inputs.toMutableList().also {it[index]=value}}
    val parsed=runCatching {if(tool.id=="caps") capacitors.map {Engineering.parse(it)} else inputs.map {Engineering.parse(it)}}
    if(tool.id=="rc") {
        CircuitPreview("rc")
        Row(horizontalArrangement=Arrangement.spacedBy(16.dp)) {
            EngInput("R · опір",inputs[0],"Ом",{update(0,it)},Modifier.weight(1f),compact=true)
            EngInput("C · ємність",inputs[1],"Ф",{update(1,it)},Modifier.weight(1f),compact=true)
        }
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            FilterChip(!discharge,{discharge=false},label={Text("↗ Заряд")},modifier=Modifier.weight(1f).heightIn(min=52.dp))
            FilterChip(discharge,{discharge=true},label={Text("↘ Розряд")},modifier=Modifier.weight(1f).heightIn(min=52.dp))
        }
        EngInput("Напруга джерела",inputs[2],"В",{update(2,it)})
        EngInput("Час від початку",inputs[3],"с",{update(3,it)})
        val v=parsed.getOrNull()
        ScopePreview(if(v!=null) 1/(v[0]*v[1]) else Double.NaN,0.0,true,discharge,v?.get(3)?:0.0)
    } else if(tool.id=="caps") {
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            FilterChip(parallel,{parallel=true},label={Text("∥ Паралельно")},modifier=Modifier.weight(1f).heightIn(min=56.dp))
            FilterChip(!parallel,{parallel=false},label={Text("— Послідовно")},modifier=Modifier.weight(1f).heightIn(min=56.dp))
        }
        CircuitPreview("caps",parallel,capacitors.size)
        if(capacitors.size>4) Text("На схемі показано 4 із ${capacitors.size} компонентів",style=MaterialTheme.typography.bodySmall)
        val entries=capacitors
        entries.forEachIndexed {i,value->
            Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                EngInput("C${i+1}",value,"Ф",{text->val list=entries.toMutableList();list[i]=text;capacitors=list},Modifier.weight(1f))
                if(entries.size>1) TextButton(onClick={capacitors=entries.filterIndexed {j,_->j!=i}},modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=64.dp)) {Text("×",style=MaterialTheme.typography.titleLarge)}
            }
        }
        OutlinedButton(onClick={capacitors=capacitors+"100n"},modifier=Modifier.fillMaxWidth().heightIn(min=54.dp)) {Text("+ Додати конденсатор")}
    } else {
        if(tool.id=="period") {val v=parsed.getOrNull();ScopePreview(v?.get(0)?:Double.NaN,v?.get(1)?:0.0)}
        if(tool.id in listOf("reactance","energy")) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {ToolGlyph("caps",Modifier.size(64.dp));ToolGlyph("inductor",Modifier.size(64.dp))}
        tool.fields.forEachIndexed {index,field->EngInput(field.first.substringBefore(","),inputs[index],field.first.substringAfter(",").trim(),{update(index,it)})}
    }
    val result=parsed.mapCatching {QuickMath.calculate(tool.id,it)}
    result.onSuccess {values->
        val shown=when(tool.id) {"caps"->listOf(values[if(parallel) 0 else 1]);"rc"->listOf(values[if(discharge) 2 else 1],values[0]);else->values}
        shown.forEach {(label,value)->MetricTile(label.substringBeforeLast(","),Engineering.display(value,label.substringAfterLast(",").trim()))}
    }.onFailure {Text(it.message?:"Перевірте введення",color=MaterialTheme.colorScheme.error)}
    var explanation by rememberSaveable {mutableStateOf(false)}
    TextButton(onClick={explanation=!explanation},modifier=Modifier.heightIn(min=48.dp)) {Text(if(explanation) "Згорнути формули ⌃" else "Формули й умови ⌄")}
    if(explanation) Text(tool.formula,style=MaterialTheme.typography.bodySmall)
}
