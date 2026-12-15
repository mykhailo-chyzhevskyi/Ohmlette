package ua.chyzhevskyi.ohmlette.datasheets.health.presentation

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.ui.Modifier

@Composable fun HealthPanel(endpoint: String, blocked: Boolean, viewModel: HealthViewModel, editEndpoint: (() -> Unit)? = null) {
    LaunchedEffect(endpoint) { viewModel.endpointChanged(endpoint) }
    val state=viewModel.state
    val loading=state is HealthUiState.Loading
    OutlinedButton(onClick={viewModel.check(endpoint)},enabled=!blocked && !loading && endpoint.isNotBlank()) {
        Text(when(state) {is HealthUiState.Loading -> "Перевіряю…";is HealthUiState.Error -> "Повторити перевірку";is HealthUiState.Success -> "Перевірити ще раз";else -> "Перевірити backend"})
    }
    when(state) {
        HealthUiState.Idle -> Unit
        is HealthUiState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
        is HealthUiState.Success -> Text("Backend доступний · ${state.health.model}",color=MaterialTheme.colorScheme.primary)
        is HealthUiState.Error -> {
            Text(healthErrorMessage(state.reason),color=MaterialTheme.colorScheme.error)
            editEndpoint?.let {edit -> TextButton(onClick=edit,enabled=!blocked) {Text("Змінити адресу")}}
        }
    }
}
