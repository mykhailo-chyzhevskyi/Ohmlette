package ua.chyzhevskyi.ohmlette.datasheets.health.presentation

import androidx.lifecycle.ViewModel
import androidx.compose.runtime.*
import java.util.concurrent.Executor
import ua.chyzhevskyi.ohmlette.datasheets.health.domain.CheckHealth

class HealthViewModel(useCase: CheckHealth, worker: Executor, delivery: Executor, private val release: () -> Unit) : ViewModel() {
    var state by mutableStateOf<HealthUiState>(HealthUiState.Idle); private set
    private val controller=HealthController(useCase,worker,delivery) {state=it}
    fun endpointChanged(endpoint: String) = controller.endpointChanged(endpoint)
    fun check(endpoint: String) = controller.check(endpoint)
    fun retry() = controller.retry()
    override fun onCleared() { controller.close(); release() }
}
