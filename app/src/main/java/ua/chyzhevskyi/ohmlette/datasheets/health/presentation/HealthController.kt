package ua.chyzhevskyi.ohmlette.datasheets.health.presentation

import java.util.concurrent.Executor
import ua.chyzhevskyi.ohmlette.datasheets.health.domain.*

sealed interface HealthUiState {
    data object Idle : HealthUiState
    data class Loading(val endpoint: String) : HealthUiState
    data class Success(val endpoint: String, val health: ServerHealth) : HealthUiState
    data class Error(val endpoint: String, val reason: HealthFailure) : HealthUiState
}

/** State transitions; caller and delivery executor serialize mutations on the UI thread. */
class HealthController(
    private val checkHealth: CheckHealth,
    private val worker: Executor,
    private val delivery: Executor,
    private val changed: (HealthUiState) -> Unit = {}
) {
    var state: HealthUiState = HealthUiState.Idle; private set
    private var endpoint = ""
    private var generation = 0
    private var active = true
    private fun update(value: HealthUiState) { state=value; changed(value) }
    fun endpointChanged(value: String) {
        if(endpoint != value) { endpoint=value; generation++; update(HealthUiState.Idle) }
    }
    fun check(value: String) {
        if(!active || state is HealthUiState.Loading) return
        endpoint=value
        val token=++generation
        update(HealthUiState.Loading(value))
        worker.execute {
            val result=checkHealth(value)
            delivery.execute {
                if(active && token == generation) update(when(result) {
                    is HealthResult.Success -> HealthUiState.Success(value,result.health)
                    is HealthResult.Failure -> HealthUiState.Error(value,result.reason)
                })
            }
        }
    }
    fun retry() {
        val failed=state as? HealthUiState.Error ?: return
        check(failed.endpoint)
    }
    fun close() { active=false; generation++ }
}

fun healthErrorMessage(reason: HealthFailure): String = when(reason) {
    HealthFailure.InvalidInput -> "Backend недоступний: вкажіть HTTP(S)-адресу без пароля та параметрів."
    HealthFailure.Network -> "Backend недоступний: немає з’єднання. Перевірте адресу та запуск сервера."
    HealthFailure.Timeout -> "Backend недоступний: час очікування вичерпано."
    HealthFailure.Server -> "Backend недоступний: сервер повернув помилку HTTP."
    HealthFailure.InvalidResponse -> "Backend недоступний: некоректна відповідь /health."
    HealthFailure.Unexpected -> "Backend недоступний: не вдалося виконати перевірку."
}
