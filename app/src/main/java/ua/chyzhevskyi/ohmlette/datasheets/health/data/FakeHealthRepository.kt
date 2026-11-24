package ua.chyzhevskyi.ohmlette.datasheets.health.data

import ua.chyzhevskyi.ohmlette.datasheets.health.domain.*

/** Explicit deterministic fake; the production composition root selects Real. */
class FakeHealthRepository(var result: HealthResult = HealthResult.Success(ServerHealth("fake-model"))) : HealthRepository {
    val calls=mutableListOf<String>()
    override fun check(endpoint: String): HealthResult { calls += endpoint; return result }
}
