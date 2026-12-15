package ua.chyzhevskyi.ohmlette

import ua.chyzhevskyi.ohmlette.tools.*
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ua.chyzhevskyi.ohmlette.datasheets.DatasheetScreen
import ua.chyzhevskyi.ohmlette.history.HistoryScreen
import ua.chyzhevskyi.ohmlette.history.HistoryViewModel
import androidx.lifecycle.ViewModelProvider
import ua.chyzhevskyi.ohmlette.datasheets.health.HealthComposition
import ua.chyzhevskyi.ohmlette.datasheets.health.presentation.HealthViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val history = ViewModelProvider(this)[HistoryViewModel::class.java]
        val health = ViewModelProvider(this,HealthComposition.factory())[HealthViewModel::class.java]
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFFFD33D), onPrimary = Color(0xFF211B00), background = Color(0xFF111318), surface = Color(0xFF191C22), surfaceVariant = Color(0xFF292D35), secondary = Color(0xFFE1C869), secondaryContainer = Color(0xFF3B3419), onSecondaryContainer = Color(0xFFFFD33D))) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Ohmlette(history,health) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun Ohmlette(history: HistoryViewModel, health: HealthViewModel) {
    var screen by rememberSaveable { mutableStateOf("home") }
    var search by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf("Усі") }
    val context = LocalContext.current
    val catalog = remember(context) { CatalogPreferences(context) }
    var favorites by remember { mutableStateOf(catalog.favorites()) }
    var recent by remember { mutableStateOf(catalog.recent()) }
    fun openTool(tool: WorkbenchTool) {
        recent = catalog.recordOpened(tool.id)
        screen = tool.id
    }
    fun toggleFavorite(tool: WorkbenchTool) { favorites = catalog.toggleFavorite(tool.id) }
    val holder=rememberSaveableStateHolder()
    val tab=if(screen in workbenchRoutes) "home" else screen
    val detail=screen == "history" && history.selected != null
    fun back() { if(detail) history.closeDetails() else screen="home" }
    BackHandler(screen != "home") { back() }
    val title=when(screen) {"units"->"Інженерні одиниці";"resistors"->"Стандартні номінали";"datasheets"->"Новий даташит";"history"->if(detail) "Картка компонента" else "Мої картки";else->allWorkbenchTools.find {it.id==screen}?.title ?: "Інструменти"}
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor=Color.Transparent,
        topBar={ Column(Modifier.background(Color(0xFF10151C))) { TopAppBar(colors=TopAppBarDefaults.topAppBarColors(containerColor=Color(0xEE10151C)),title={ Text(title,style=MaterialTheme.typography.titleLarge) },
            navigationIcon={if(detail || screen in workbenchRoutes) TextButton(onClick={back()}) {Text("Назад")}})
            if(screen=="home") Column(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(search,{search=it},label={Text("Знайти інструмент")},singleLine=true,modifier=Modifier.fillMaxWidth(),trailingIcon={if(search.isNotBlank()) IconButton(onClick={search=""}) {Text("×",style=MaterialTheme.typography.titleLarge)}})
                        TouchPicker("Категорія інструментів",(listOf("Усі")+groupOrder).map {it to it},group,{group=it},Modifier.fillMaxWidth())

            }
        } },
        bottomBar={ NavigationBar(containerColor=Color(0xF210151C)) {
            listOf(Triple("home","∑","Інструменти"),Triple("datasheets","+","Даташити"),Triple("history","▤","Картки")).forEach { (route,icon,label) ->
                NavigationBarItem(selected=tab == route,onClick={if(route == "history") history.closeDetails(); screen=route},icon={Text(icon,style=MaterialTheme.typography.titleLarge)},label={Text(label,maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)})
            }
        } }
    ) { padding ->
        holder.SaveableStateProvider(screen) {
            val scroll=rememberScrollState()
            LaunchedEffect(history.selected?.id,screen) {if(screen == "history") scroll.scrollTo(0)}
            Box(Modifier.fillMaxSize().padding(padding).imePadding()) {
            BenchBackground {scroll.value.toFloat()}
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal=16.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                when(screen) {
                    "home" -> {
                        BenchHeading()
                        val filtered=allWorkbenchTools.filter {(group=="Усі" || it.group==group) && (it.title+" "+it.description+" "+it.group+" "+it.id).contains(search,true)}
                        if(filtered.isEmpty()) Column { Text("Нічого не знайдено. Змініть пошук або категорію.");TextButton(onClick={search="";group="Усі"}) {Text("Очистити пошук і фільтри")} }
                        CatalogSection("Обране", filtered.filter { it.id in favorites }, favorites, ::openTool, ::toggleFavorite)
                        if(favorites.isEmpty() && search.isBlank() && group == "Усі") {
                            Text("Торкніться зірки біля інструмента, щоб додати його до обраного.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        CatalogSection("Нещодавні", recent.mapNotNull { id -> filtered.find { it.id == id } }, favorites, ::openTool, ::toggleFavorite)
                        groupOrder.forEach {category->
                            val items=filtered.filter {it.group==category}
                            if(items.isNotEmpty()) {
                                Text("$category · ${items.size}",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
                                items.forEach {tool->Tool(tool,tool.id in favorites,{openTool(tool)},{toggleFavorite(tool)})}
                            }
                        }

                    }
                    in workbenchRoutes -> WorkbenchScreen(screen)
                    "datasheets" -> DatasheetScreen(history,health) {id->history.open(id);screen="history"}
                    "history" -> HistoryScreen(history) {screen="datasheets"}
                }
                Spacer(Modifier.height(8.dp))
            }
            }
        }
    }
}
}
@Composable private fun CatalogSection(title: String, tools: List<WorkbenchTool>, favorites: Set<String>, open: (WorkbenchTool) -> Unit, toggle: (WorkbenchTool) -> Unit) {
    if(tools.isEmpty()) return
    Text("$title · ${tools.size}",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
    tools.forEach {tool -> Tool(tool,tool.id in favorites,{open(tool)},{toggle(tool)})}
}

@Composable private fun Tool(tool: WorkbenchTool, favorite: Boolean, action: () -> Unit, toggleFavorite: () -> Unit) {
    OutlinedCard(onClick=action,modifier=Modifier.fillMaxWidth().benchPanel(),colors=CardDefaults.outlinedCardColors(containerColor=Color.Transparent),border=androidx.compose.foundation.BorderStroke(0.dp,Color.Transparent)) {
        Row(Modifier.padding(16.dp),horizontalArrangement=Arrangement.spacedBy(16.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).benchPanel(true).padding(8.dp)) {ToolGlyph(tool.glyph,Modifier.fillMaxSize())}
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(tool.title,style=MaterialTheme.typography.titleMedium)
                Text(tool.description,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconToggleButton(checked=favorite,onCheckedChange={toggleFavorite()},modifier=Modifier.size(48.dp).semantics {
                contentDescription=if(favorite) "Прибрати ${tool.title} з обраного" else "Додати ${tool.title} до обраного"
            }) {
                Text(if(favorite) "★" else "☆",style=MaterialTheme.typography.headlineSmall,color=if(favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›",color=MaterialTheme.colorScheme.primary)
        }
    }
}
