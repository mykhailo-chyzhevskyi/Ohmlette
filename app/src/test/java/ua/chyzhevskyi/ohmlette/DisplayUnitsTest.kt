package ua.chyzhevskyi.ohmlette
import org.junit.Assert.assertEquals
import org.junit.Test
class DisplayUnitsTest {
    @Test fun engineeringUnits() {
        assertEquals("1,32 мкФ",Engineering.display(1.32e-6,"Ф"))
        assertEquals("64,327 нФ",Engineering.display(6.4327485e-8,"Ф"))
        assertEquals("1 мс",Engineering.display(0.001,"с"))
        assertEquals("90 °",Engineering.display(90.0,"°"))
        assertEquals("4,7 кОм",Engineering.display(4700.0,"Ом"))
        assertEquals("0 В",Engineering.display(0.0,"В"))
    }
}
