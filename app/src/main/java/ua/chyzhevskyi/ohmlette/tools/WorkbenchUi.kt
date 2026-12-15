package ua.chyzhevskyi.ohmlette.tools

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import ua.chyzhevskyi.ohmlette.calculations.core.Calculation

/** Shared phone layouts: useful output first, editable parameters second. */
@Composable fun ParameterGrid(fields:List<ToolField>,values:List<String>,change:(Int,String)->Unit) {
    val fontScale=LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns=if(maxWidth<340.dp || fontScale>1.2f) 1 else 2
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
            fields.indices.toList().chunked(columns).forEach {row->
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    row.forEach {i->NumberInput(fields[i],values[i],{change(i,it)},Modifier.weight(1f),next=i<fields.lastIndex)}
                    if(row.size<columns) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable fun ResultSummary(result:Calculation,shortLabels:Boolean=false) {
    val density=LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val count=if(maxWidth<340.dp || density.fontScale>1.2f) 1 else if(result.values.size==3) 3 else 2
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            result.values.chunked(count).forEach {row->Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                row.forEachIndexed {i,item->
                    OutlinedCard(Modifier.weight(1f),colors=CardDefaults.outlinedCardColors(containerColor=MaterialTheme.colorScheme.surface.copy(alpha=.93f))) {
                        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            Text(if(shortLabels && item.label.startsWith("RMS")) "RMS" else item.label,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(displayMeasure(item.value,item.unit),style=if(row.size>=3) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,color=if(i==0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }}
        }
    }
}

@Composable fun DetailDisclosure(title:String,content:@Composable ColumnScope.()->Unit) {
    var expanded by rememberSaveable {mutableStateOf(false)}
    Column(Modifier.fillMaxWidth()) {
        TextButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text((if(expanded) "▾ " else "▸ ")+title)}
        if(expanded) Column(verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
    }
}
