package ua.chyzhevskyi.ohmlette.datasheets.health.data

import ua.chyzhevskyi.ohmlette.datasheets.health.domain.*

data class HealthDto(val status: String?, val ai: String?)
object HealthMapper {
    fun map(dto: HealthDto): HealthResult = if(dto.status == "ok")
        HealthResult.Success(ServerHealth(dto.ai ?: "status: ok"))
    else HealthResult.Failure(HealthFailure.InvalidResponse)
}
