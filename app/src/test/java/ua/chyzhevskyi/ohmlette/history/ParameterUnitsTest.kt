package ua.chyzhevskyi.ohmlette.history
import org.junit.Test
import org.junit.Assert.*
class ParameterUnitsTest {
    @Test fun wrongResistanceUnitIsFlaggedInsteadOfConverted() {
        assertNotNull(parameterUnitIssue("Опір RDS(on)","mW"))
        assertNull(parameterUnitIssue("Опір RDS(on)","mΩ"))
        assertNull(parameterUnitIssue("RDS(on)","ohm"))
        assertNull(parameterUnitIssue("Потужність","mW"))
    }
}
