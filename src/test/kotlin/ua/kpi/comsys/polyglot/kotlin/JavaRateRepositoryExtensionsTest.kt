package ua.kpi.comsys.polyglot.kotlin

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import ua.kpi.comsys.polyglot.java.JavaRateRepository

class JavaRateRepositoryExtensionsTest {

    @Test
    fun `formattedHeader contains module code`() {
        assertEquals("[PROVIDER: FX-RISK-25]", JavaRateRepository().formattedHeader())
    }
}