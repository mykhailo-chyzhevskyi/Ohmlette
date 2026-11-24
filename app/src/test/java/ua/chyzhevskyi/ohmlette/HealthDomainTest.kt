package ua.chyzhevskyi.ohmlette

import org.junit.Assert.*
import org.junit.Test
import ua.chyzhevskyi.ohmlette.datasheets.health.domain.*
import ua.chyzhevskyi.ohmlette.datasheets.health.data.*
import ua.chyzhevskyi.ohmlette.datasheets.*
import java.io.IOException
import java.net.SocketTimeoutException

class HealthDomainTest {
    @Test fun mapsApiToDomain() {
        assertEquals(HealthResult.Success(ServerHealth("bayes")),HealthMapper.map(HealthDto("ok","bayes")))
    }
    @Test fun missingAiKeepsFallback() {
        assertEquals(HealthResult.Success(ServerHealth("status: ok")),HealthMapper.map(HealthDto("ok",null)))
    }
    @Test fun rejectsMissingOrWrongStatus() {
        for(status in listOf(null,"down","OK")) assertEquals(HealthResult.Failure(HealthFailure.InvalidResponse),HealthMapper.map(HealthDto(status,null)))
    }
    @Test fun validatesBeforeCallingDependency() {
        val fake=FakeHealthRepository(); val use=CheckHealth(fake)
        for(url in listOf("", "file:///a", "http://", "http://user:secret@localhost", "http://localhost?token=secret", "http://localhost#x"))
            assertEquals(HealthResult.Failure(HealthFailure.InvalidInput),use(url))
        assertTrue(fake.calls.isEmpty())
    }
    @Test fun normalizesEndpoint() {
        val fake=FakeHealthRepository();CheckHealth(fake)("  http://localhost:8000/  ")
        assertEquals(listOf("http://localhost:8000"),fake.calls)
    }
    @Test fun fakeCanFailWithoutNetwork() {
        val fake=FakeHealthRepository(HealthResult.Failure(HealthFailure.Network))
        assertEquals(fake.result,CheckHealth(fake)("http://localhost:8000"))
    }
    @Test fun mapsTechnicalErrorsWithoutTheirMessages() {
        val cases=listOf(SocketTimeoutException("secret") to HealthFailure.Timeout, IOException("secret") to HealthFailure.Network,
            HealthHttpException(503) to HealthFailure.Server, HealthResponseException() to HealthFailure.InvalidResponse,
            IllegalStateException("secret") to HealthFailure.Unexpected)
        for((error,expected) in cases) {
            val repository=RealHealthRepository(fetch={throw error},decode={error("must not decode")})
            assertEquals(HealthResult.Failure(expected),repository.check("unused"))
        }
    }
    @Test fun malformedBodyBecomesInvalidResponse() {
        val repo=RealHealthRepository(fetch={"broken"},decode={throw IllegalArgumentException("JSON")})
        assertEquals(HealthResult.Failure(HealthFailure.InvalidResponse),repo.check("unused"))
    }
    @Test fun unexpectedRepositoryExceptionIsControlled() {
        assertEquals(HealthResult.Failure(HealthFailure.Unexpected),CheckHealth(HealthRepository {error("secret")})("http://localhost"))
    }
}
