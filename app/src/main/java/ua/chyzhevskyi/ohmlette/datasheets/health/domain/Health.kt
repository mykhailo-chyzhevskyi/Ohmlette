package ua.chyzhevskyi.ohmlette.datasheets.health.domain

import java.net.URI

data class ServerHealth(val model: String)
enum class HealthFailure { InvalidInput, Network, Timeout, Server, InvalidResponse, Unexpected }
sealed interface HealthResult {
    data class Success(val health: ServerHealth) : HealthResult
    data class Failure(val reason: HealthFailure) : HealthResult
}
fun interface HealthRepository { fun check(endpoint: String): HealthResult }

class CheckHealth(private val repository: HealthRepository) {
    operator fun invoke(endpoint: String): HealthResult {
        val normalized = endpoint.trim().trimEnd('/')
        val valid = runCatching {
            val uri=URI(normalized)
            uri.scheme in listOf("http","https") && !uri.host.isNullOrBlank() &&
                uri.userInfo == null && uri.query == null && uri.fragment == null && uri.port in -1..65535
        }.getOrDefault(false)
        if(!valid) return HealthResult.Failure(HealthFailure.InvalidInput)
        return try { repository.check(normalized) }
        catch(_: Exception) { HealthResult.Failure(HealthFailure.Unexpected) }
    }
}
