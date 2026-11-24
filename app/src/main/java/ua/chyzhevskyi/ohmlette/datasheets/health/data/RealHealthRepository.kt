package ua.chyzhevskyi.ohmlette.datasheets.health.data

import org.json.JSONObject
import ua.chyzhevskyi.ohmlette.datasheets.BackendHealthClient
import ua.chyzhevskyi.ohmlette.datasheets.HealthHttpException
import ua.chyzhevskyi.ohmlette.datasheets.HealthResponseException
import ua.chyzhevskyi.ohmlette.datasheets.health.domain.*
import java.io.IOException
import java.net.SocketTimeoutException

object HealthJson {
    fun decode(body: String): HealthDto {
        val json=JSONObject(body)
        val status=json.opt("status") as? String
        val ai=if(json.has("ai")) json.get("ai") as? String
            ?: throw HealthResponseException() else null
        return HealthDto(status,ai)
    }
}

class RealHealthRepository(
    private val fetch: (String) -> String = BackendHealthClient()::check,
    private val decode: (String) -> HealthDto = HealthJson::decode
) : HealthRepository {
    override fun check(endpoint: String): HealthResult = try {
        val body=fetch(endpoint)
        val dto=try { decode(body) } catch(_: Exception) { throw HealthResponseException() }
        HealthMapper.map(dto)
    } catch(error: Exception) { HealthResult.Failure(category(error)) }

    companion object {
        fun category(error: Exception) = when(error) {
            is SocketTimeoutException -> HealthFailure.Timeout
            is HealthHttpException -> HealthFailure.Server
            is HealthResponseException -> HealthFailure.InvalidResponse
            is IOException -> HealthFailure.Network
            else -> HealthFailure.Unexpected
        }
    }
}
