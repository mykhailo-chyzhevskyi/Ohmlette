package ua.chyzhevskyi.ohmlette.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun timestamp(time: Long) = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault()).format(Date(time))

@Composable fun HistoryScreen(viewModel: HistoryViewModel) {
    var deleting by remember { mutableStateOf<HistoryRecord?>(null) }
    LaunchedEffect(Unit) { viewModel.load() }
    BackHandler(viewModel.selected != null) { viewModel.closeDetails() }
    Text("Історія даташитів", style = MaterialTheme.typography.headlineSmall)
    if(viewModel.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
    viewModel.error?.let {
        Text(it, color = MaterialTheme.colorScheme.error)
        TextButton(onClick = { viewModel.load() }) { Text("Повторити") }
    }
    val selected = viewModel.selected
    if(selected != null) {
        TextButton(onClick = { viewModel.closeDetails() }) { Text("← До списку") }
        Text("Історичний результат від ${timestamp(selected.createdAt)}")
        Text(selected.partNumber, style = MaterialTheme.typography.titleLarge)
        Text("Статус запиту: готово · AI-дані: неперевірено")
        Text("Джерело: ${selected.sourceSummary}")
        val card = runCatching { JSONObject(selected.resultJson) }.getOrNull()
        if(card == null) Text("Не вдалося прочитати збережений результат", color = MaterialTheme.colorScheme.error)
        else {
            Text(selected.resultSummary, style = MaterialTheme.typography.titleMedium)
            Text(card.optString("summary"))
            if(!card.optBoolean("partFound")) Text("Артикул не знайдено в документі")
            val evidence = card.getJSONArray("evidence")
            for(i in 0 until evidence.length()) {
                val item = evidence.getJSONObject(i)
                Text("Сторінка ${item.getInt("page")}", style = MaterialTheme.typography.titleMedium)
                Text(item.getString("quote"))
            }
            Text("Текст картки доступний офлайн. Сам PDF на телефон не зберігається.", style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(onClick = { deleting = selected }, enabled = !viewModel.loading) { Text("Видалити запис") }
    } else if(!viewModel.loading && viewModel.records.isEmpty() && viewModel.error == null) {
        Text("Історія порожня. Створіть картку даташита — успішний результат збережеться автоматично.")
    } else {
        Text("Записів: ${viewModel.records.size} · новіші зверху")
        viewModel.records.forEach { record ->
            OutlinedCard(onClick = { viewModel.open(record.id) }, enabled = !viewModel.loading, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(record.partNumber, style = MaterialTheme.typography.titleMedium)
                    Text(timestamp(record.createdAt))
                    Text("${record.resultSummary} · готово · неперевірено")
                    Text(record.sourceSummary, maxLines = 2, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    deleting?.let { record ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Видалити запис?") },
            text = { Text("${record.partNumber}, ${timestamp(record.createdAt)}. Цю дію не можна скасувати.") },
            confirmButton = { TextButton(onClick = { deleting = null; viewModel.delete(record.id) }) { Text("Видалити") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Залишити") } })
    }
}
