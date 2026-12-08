package ua.kpi.comsys.polyglot.kotlin

import java.math.BigDecimal
import java.util.concurrent.CompletionException
import java.util.concurrent.ConcurrentLinkedQueue
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import ua.kpi.comsys.polyglot.java.ConversionRequest
import ua.kpi.comsys.polyglot.java.JavaRateRepository

class CurrencyRiskProcessorTest {

    /** Репозиторій, що запам'ятовує, чи виклик відбувся на віртуальному потоці. */
    private class RecordingRepository : JavaRateRepository() {
        val virtualFlags = ConcurrentLinkedQueue<Boolean>()

        override fun findExchangeRate(from: String, to: String): BigDecimal? {
            virtualFlags += Thread.currentThread().isVirtual
            return super.findExchangeRate(from, to)
        }
    }

    /** Репозиторій, що імітує збій бази даних. */
    private class FailingRepository : JavaRateRepository() {
        override fun findExchangeRate(from: String, to: String): BigDecimal? =
            throw IllegalStateException("Database is down")
    }

    private fun request(from: String, to: String, amount: String) =
        ConversionRequest(from, to, BigDecimal(amount))

    private fun assertAmount(expected: String, actual: BigDecimal) =
        assertEquals(0, BigDecimal(expected).compareTo(actual), "expected $expected, but was $actual")

    @Test
    fun `applies exchange rate and fee multiplier`() {
        CurrencyRiskProcessor(JavaRateRepository()).use { processor ->
            val result = runBlocking {
                processor.processBatchConversions(listOf(request("USD", "UAH", "100.00")), BigDecimal.ONE)
            }
            // 100 * 41.50 * 1.01
            assertAmount("4191.50", result.single())
        }
    }

    @Test
    fun `uses fallback rate when repository returns null`() {
        CurrencyRiskProcessor(JavaRateRepository()).use { processor ->
            val result = runBlocking {
                processor.processBatchConversions(listOf(request("UAH", "EUR", "1000")), BigDecimal("0.025"))
            }
            // 1000 * 0.025 (fallback) * 1.01
            assertAmount("25.25", result.single())
        }
    }

    @Test
    fun `preserves order of requests`() {
        CurrencyRiskProcessor(JavaRateRepository()).use { processor ->
            val result = runBlocking {
                processor.processBatchConversions(
                    listOf(
                        request("USD", "UAH", "1"),
                        request("EUR", "UAH", "1"),
                        request("GBP", "UAH", "1"),
                    ),
                    BigDecimal.ONE,
                )
            }
            assertAmount("41.915", result[0])
            assertAmount("48.783", result[1])
            assertAmount("55.752", result[2])
        }
    }

    @Test
    fun `returns empty list for empty batch`() {
        CurrencyRiskProcessor(JavaRateRepository()).use { processor ->
            val result = runBlocking { processor.processBatchConversions(emptyList(), BigDecimal.ONE) }
            assertTrue(result.isEmpty())
        }
    }

    @Test
    fun `processes requests in parallel`() {
        val requests = List(20) { request("USD", "UAH", "10") }
        CurrencyRiskProcessor(JavaRateRepository()).use { processor ->
            val start = System.nanoTime()
            runBlocking { processor.processBatchConversions(requests, BigDecimal.ONE) }
            val elapsedMs = (System.nanoTime() - start) / 1_000_000
            // Послідовно: 20 * 150..250 мс = 3000..5000 мс.
            assertTrue(elapsedMs < 1_500, "batch is not parallel: $elapsedMs ms")
        }
    }

    @Test
    fun `repository calls run on virtual threads`() {
        val repository = RecordingRepository()
        CurrencyRiskProcessor(repository).use { processor ->
            processor.convertBatchAsync(List(5) { request("USD", "UAH", "1") }).join()
        }
        assertEquals(5, repository.virtualFlags.size)
        assertTrue(repository.virtualFlags.all { it }, "some calls ran on platform threads")
    }

    @Test
    fun `facade uses default arguments`() {
        CurrencyRiskProcessor(JavaRateRepository()).use { processor ->
            val result = processor.convertBatchAsync(listOf(request("UAH", "EUR", "1000"))).join()
            // fallbackRate за замовчуванням = 1: 1000 * 1 * 1.01
            assertAmount("1010", result.single())
        }
    }

    @Test
    fun `facade rejects invalid arguments synchronously`() {
        CurrencyRiskProcessor(JavaRateRepository()).use { processor ->
            assertThrows<IllegalArgumentException> { processor.convertBatchAsync(emptyList(), BigDecimal.ZERO) }
            assertThrows<IllegalArgumentException> {
                processor.convertBatchAsync(emptyList(), BigDecimal("-1"))
            }
            assertThrows<IllegalArgumentException> {
                processor.convertBatchAsync(emptyList(), BigDecimal.ONE, " ")
            }
        }
    }

    @Test
    fun `suspend function rejects invalid fallback rate`() {
        CurrencyRiskProcessor(JavaRateRepository()).use { processor ->
            assertThrows<IllegalArgumentException> {
                runBlocking { processor.processBatchConversions(emptyList(), BigDecimal.ZERO) }
            }
        }
    }

    @Test
    fun `repository failure completes future exceptionally`() {
        CurrencyRiskProcessor(FailingRepository()).use { processor ->
            val future = processor.convertBatchAsync(listOf(request("USD", "UAH", "1")))
            val error = assertThrows<CompletionException> { future.join() }
            assertTrue(error.cause is IllegalStateException, "unexpected cause: ${error.cause}")
        }
    }

    @Test
    fun `close can be called repeatedly`() {
        val processor = CurrencyRiskProcessor(JavaRateRepository())
        processor.close()
        processor.close()
    }
}