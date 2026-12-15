package ua.chyzhevskyi.ohmlette.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import ua.chyzhevskyi.ohmlette.*
import ua.chyzhevskyi.ohmlette.calculations.components.*
import ua.chyzhevskyi.ohmlette.calculations.core.*

private fun encodeNetwork(n:NetworkNode):JSONObject = when(n) {
    is NetworkNode.Part->JSONObject().put("value",n.text).put("tolerance",n.tolerance)
    is NetworkNode.Group->JSONObject().put("connection",n.connection.name).put("children",JSONArray(n.children.map {encodeNetwork(it)}))
}
private fun decodeNetwork(n:JSONObject):NetworkNode = if(n.has("value")) NetworkNode.Part(n.getString("value"),n.optString("tolerance","1")) else NetworkNode.Group(Connection.valueOf(n.getString("connection")),n.getJSONArray("children").let {a->(0 until a.length()).map {decodeNetwork(a.getJSONObject(it))}})
private data class NetworkRow(val path:List<Int>,val node:NetworkNode,val label:String)
private fun flattenNetwork(root:NetworkNode):List<NetworkRow> {
    val rows=mutableListOf<NetworkRow>();var number=0
    fun visit(n:NetworkNode,path:List<Int>) {rows.add(NetworkRow(path,n,if(n is NetworkNode.Part) "${++number}" else "Група ${if(path.isEmpty()) "основна" else path.joinToString("."){(it+1).toString()}}"));if(n is NetworkNode.Group) n.children.forEachIndexed {i,child->visit(child,path+i)}}
    visit(root,emptyList());return rows
}
@Composable fun NetworkScreen() {
    var kind by rememberSaveable {mutableStateOf("R")}
    val context=LocalContext.current
    val prefs=remember {context.getSharedPreferences("passive-networks",0)}
    fun initial(cap:Boolean)=encodeNetwork(NetworkNode.Group(Connection.SERIES,listOf(NetworkNode.Part(if(cap) "1u" else "1k"),NetworkNode.Group(Connection.PARALLEL,listOf(NetworkNode.Part(if(cap) "100n" else "2k"),NetworkNode.Part(if(cap) "100n" else "2k")))))).toString()
    var encodedR by rememberSaveable {mutableStateOf(prefs.getString("R",null)?:initial(false))}
    var encodedC by rememberSaveable {mutableStateOf(prefs.getString("C",null)?:initial(true))}
    val encoded=if(kind=="R") encodedR else encodedC
    fun saveEncoded(value:String) {if(kind=="R") encodedR=value else encodedC=value}
    var undoEncoded by rememberSaveable {mutableStateOf<String?>(null)}
    var undoKind by rememberSaveable {mutableStateOf("")}
    var undoSelection by rememberSaveable {mutableStateOf("")}
    var undoAction by rememberSaveable {mutableStateOf("видалення")}
    var moving by remember {mutableStateOf(false)}
    var moveDestination by remember {mutableStateOf<String?>(null)}
    var moveError by remember {mutableStateOf<String?>(null)}
    var saved by remember {mutableStateOf(false)}
    var selectedKey by rememberSaveable {mutableStateOf("")}
    var deleting by remember {mutableStateOf(false)}
    var componentEditor by rememberSaveable {mutableStateOf(false)}
    val root=remember(encoded) {decodeNetwork(JSONObject(encoded))}
    val rows=remember(root) {flattenNetwork(root)}
    val path=selectedKey.split('/').filter {it.isNotBlank()}.map {it.toInt()}
    val selected=runCatching {PassiveNetwork.nodeAt(root,path)}.getOrElse {root}
    fun change(fn:(NetworkNode)->NetworkNode) {undoEncoded=null;saveEncoded(encodeNetwork(PassiveNetwork.update(root,path,fn)).toString());saved=false}
    val unit=if(kind=="R") "Ом" else "Ф"
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {FilterChip(kind=="R",{kind="R";selectedKey=""},label={Text("Резистори")},modifier=Modifier.heightIn(min=48.dp));FilterChip(kind=="C",{kind="C";selectedKey=""},label={Text("Конденсатори")},modifier=Modifier.heightIn(min=48.dp))}
    val selectedRow=rows.firstOrNull {it.path==path}
    val selectedName=if(selected is NetworkNode.Part) "$kind${selectedRow?.label.orEmpty()}" else selectedRow?.label?:"Основна група"
    val pathLabel="Основна група"+(if(path.isEmpty()) "" else " → "+path.indices.joinToString(" → ") {depth->
        val prefix=path.take(depth+1)
        val row=rows.firstOrNull {it.path==prefix}
        if(row?.node is NetworkNode.Part) "$kind${row.label}" else "Група "+prefix.joinToString(".") {(it+1).toString()}
    })
    Text("Вибрано: $selectedName",style=MaterialTheme.typography.titleMedium)
    Text(pathLabel,style=MaterialTheme.typography.bodySmall)
    if(path.isNotEmpty()) TextButton(onClick={selectedKey=path.dropLast(1).joinToString("/");componentEditor=false}) {Text("↑ До батьківської групи")}
    Text("Торкніться компонента на схемі або виберіть його зі списку",style=MaterialTheme.typography.bodySmall)
    NetworkDiagram(root,kind=="C",selectedKey) {selectedKey=it;componentEditor=true}
    if(componentEditor && selected is NetworkNode.Part) CircuitValueEditor(
        title="$selectedName — ${if(kind=="R") "опір" else "ємність"}",
        value=selected.text,unit=unit,onValue={text->change {(it as NetworkNode.Part).copy(text=text)}},
        onDismiss={componentEditor=false},tolerance=selected.tolerance,
        onTolerance={text->change {(it as NetworkNode.Part).copy(tolerance=text)}}
    )
    runCatching {PassiveNetwork.calculate(root,if(kind=="R") ComponentKind.RESISTOR else ComponentKind.CAPACITOR)}.onSuccess {v->ResultSummary(Calculation(listOf(Measure("Еквівалентний номінал",v.nominal,unit),Measure("Мінімум за допусками",v.minimum,unit),Measure("Максимум за допусками",v.maximum,unit)),listOf("${v.parts} компонентів. Межі за одночасними крайніми значеннями допусків; незалежні додатні пасивні компоненти.")))}.onFailure {Text(it.message?:"Перевірте мережу",color=MaterialTheme.colorScheme.error)}
    Text("Редактор мережі",style=MaterialTheme.typography.titleSmall)
    DetailDisclosure("Список компонентів і груп · альтернативне керування") {
    rows.forEach {row->
        val key=row.path.joinToString("/");val node=row.node
        OutlinedCard(onClick={selectedKey=key;componentEditor=node is NetworkNode.Part},modifier=Modifier.semantics {stateDescription=if(key==selectedKey) "Вибрано" else "Не вибрано"}.fillMaxWidth().padding(start=(row.path.size.coerceAtMost(4)*10).dp),border=BorderStroke(if(key==selectedKey) 2.dp else 1.dp,if(key==selectedKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
            Row(Modifier.fillMaxWidth().heightIn(min=56.dp).padding(12.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                if(node is NetworkNode.Part) ToolGlyph(if(kind=="R") "resistors" else "caps",Modifier.size(28.dp)) else Text(if((node as NetworkNode.Group).connection==Connection.SERIES) "—" else "∥",style=MaterialTheme.typography.headlineSmall)
                Column(Modifier.weight(1f)) {
                    Text(if(node is NetworkNode.Part) "${kind}${row.label} · ${node.text} $unit" else row.label,style=MaterialTheme.typography.titleMedium)
                    Text(if(node is NetworkNode.Part) "Допуск ±${node.tolerance}%" else if((node as NetworkNode.Group).connection==Connection.SERIES) "Послідовно · ${node.children.size} гілок" else "Паралельно · ${node.children.size} гілок",style=MaterialTheme.typography.bodySmall)
                }
                if(key==selectedKey) Text("●",color=MaterialTheme.colorScheme.primary)
            }
        }
    }
    }
    HorizontalDivider()
    if(selected is NetworkNode.Part) {
        EngInput("Номінал вибраного компонента",selected.text,unit,{text->change {(it as NetworkNode.Part).copy(text=text)}})
        NumberInput(ToolField("Допуск","%","1"),selected.tolerance,{text->change {(it as NetworkNode.Part).copy(tolerance=text)}})
    } else {
        selected as NetworkNode.Group
        Text("Нові елементи додаються до: $selectedName",style=MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {Connection.entries.forEach {connection->FilterChip(selected.connection==connection,{change {(it as NetworkNode.Group).copy(connection=connection)}},label={Text(if(connection==Connection.SERIES) "— Послідовно" else "∥ Паралельно")},modifier=Modifier.heightIn(min=48.dp))}}
        Button(onClick={change {(it as NetworkNode.Group).copy(children=it.children+NetworkNode.Part(if(kind=="R") "1k" else "100n"))}},modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) {Text("+ ${if(kind=="R") "Резистор" else "Конденсатор"}")}
        OutlinedButton(onClick={
            val added=NetworkNode.Group(if(selected.connection==Connection.SERIES) Connection.PARALLEL else Connection.SERIES,
                listOf(NetworkNode.Part(if(kind=="R") "1k" else "100n"),NetworkNode.Part(if(kind=="R") "1k" else "100n")))
            change {node->val group=node as NetworkNode.Group;group.copy(children=group.children+added)}
        },enabled=path.size<16,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("+ Вкладена група")}

    }
    if(path.isNotEmpty()) {
        val parentPath=path.dropLast(1)
        val siblings=(PassiveNetwork.nodeAt(root,parentPath) as NetworkNode.Group).children
        Text("Порядок у батьківській групі",style=MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf(-1 to "↑ Раніше",1 to "↓ Пізніше").forEach {(step,label)->
                OutlinedButton(onClick={
                    val oldIndex=path.last();val newIndex=oldIndex+step
                    saveEncoded(encodeNetwork(PassiveNetwork.update(root,parentPath) {node->
                        val group=node as NetworkNode.Group
                        val children=group.children.toMutableList()
                        val moved=children.removeAt(oldIndex);children.add(newIndex,moved)
                        group.copy(children=children)
                    }).toString())
                    selectedKey=(parentPath+newIndex).joinToString("/");undoEncoded=null;saved=false
                },enabled=path.last()+step in siblings.indices,modifier=Modifier.weight(1f).heightIn(min=48.dp)) {Text(label)}
            }
        }
    }
    if(path.isNotEmpty()) OutlinedButton(onClick={moving=true;moveDestination=null;moveError=null},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Перемістити в іншу групу…")}
    if(moving) {
        val destinations=rows.filter {it.node is NetworkNode.Group && canMoveNetworkNode(root,path,it.path)}
        val destination=destinations.firstOrNull {it.path.joinToString("/")==moveDestination}
        AlertDialog(onDismissRequest={moving=false},title={Text("Перемістити $selectedName")},text={
            Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Оберіть групу призначення. Елемент буде додано в її кінець разом із вкладеними компонентами. Порожня вихідна група залишиться в мережі.")
                if(destinations.isEmpty()) Text("Немає іншої доступної групи. Створіть групу поза вибраним елементом і повторіть дію.")
                destinations.forEach {row->
                    val key=row.path.joinToString("/")
                    val group=row.node as NetworkNode.Group
                    OutlinedCard(onClick={moveDestination=key;moveError=null},modifier=Modifier.fillMaxWidth().semantics {stateDescription=if(moveDestination==key) "Вибрано" else "Не вибрано"},border=BorderStroke(if(moveDestination==key) 2.dp else 1.dp,if(moveDestination==key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(row.label,style=MaterialTheme.typography.titleMedium)
                            Text("Основна група"+(if(row.path.isEmpty()) "" else " → "+row.path.joinToString(" → ") {(it+1).toString()}),style=MaterialTheme.typography.bodySmall)
                            Text((if(group.connection==Connection.SERIES) "Послідовно" else "Паралельно")+" · ${group.children.size} елементів",style=MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                destination?.let {Text("Призначення: ${it.label}",style=MaterialTheme.typography.titleSmall)}
                moveError?.let {Text(it,color=MaterialTheme.colorScheme.error)}
            }
        },confirmButton={TextButton(onClick={
            destination?.let {target->
                runCatching {moveNetworkNode(root,path,target.path)}.onSuccess {moved->
                    undoEncoded=encoded;undoKind=kind;undoSelection=selectedKey;undoAction="переміщення"
                    saveEncoded(encodeNetwork(moved.root).toString());selectedKey=moved.selectedPath.joinToString("/")
                    componentEditor=false;saved=false;moving=false
                }.onFailure {moveError=it.message?:"Не вдалося перемістити елемент"}
            }
        },enabled=destination!=null) {Text("Перемістити")}},dismissButton={TextButton(onClick={moving=false}) {Text("Залишити на місці")}})
    }
    if(path.isNotEmpty()) TextButton(onClick={deleting=true}) {Text("Видалити вибраний елемент",color=MaterialTheme.colorScheme.error)}
    if(deleting) AlertDialog(onDismissRequest={deleting=false},title={Text("Видалити елемент мережі?")},text={Text("Вкладені компоненти цієї групи також буде прибрано.")},confirmButton={TextButton(onClick={undoEncoded=encoded;undoKind=kind;undoSelection=selectedKey;undoAction="видалення";val parent=path.dropLast(1);saveEncoded(encodeNetwork(PassiveNetwork.update(root,parent) {val g=it as NetworkNode.Group;g.copy(children=g.children.filterIndexed {i,_->i!=path.last()})}).toString());selectedKey=parent.joinToString("/");saved=false;deleting=false}) {Text("Видалити")}},dismissButton={TextButton(onClick={deleting=false}) {Text("Скасувати")}})
    if(undoEncoded!=null && undoKind==kind) OutlinedButton(onClick={
        undoEncoded?.let {saveEncoded(it)};selectedKey=undoSelection;undoEncoded=null;saved=false
    },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Скасувати останнє $undoAction")}
    Button(onClick={prefs.edit().putString(kind,encoded).apply();saved=true},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text(if(saved) "Мережу збережено" else "Зберегти мережу офлайн")}

}

