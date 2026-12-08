package ua.kpi.comsys.polyglot.kotlin

import java.math.BigDecimal
import java.util.concurrent.Executors
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import ua.kpi.comsys.polyglot.java.ConversionRequest
import ua.kpi.comsys.polyglot.java.JavaRateRepository

/**
 * Сервіс пакетної мультивалютної конвертації з урахуванням комісії.
 *
 * Кожен запит обробляється в окремій корутині на [LoomDispatcher], тобто на власному
 * віртуальному потоці Java 25. Блокуючі виклики репозиторію виконуються паралельно,
 * і час пакета близький до часу найповільнішого запиту, а не до їхньої суми.
 *
 * Сервіс володіє пулом віртуальних потоків, тому його треба закривати ([close]).
 */
class CurrencyRiskProcessor(
    private val repository: JavaRateRepository,
) : AutoCloseable {

    /** Диспатчер корутин поверх віртуальних потоків (назва за специфікацією). */
    @Suppress("PropertyName")
    private val LoomDispatcher: ExecutorCoroutineDispatcher =
        Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()

    suspend fun processBatchConversions(
        requests: List<ConversionRequest>,
        fallbackRate: BigDecimal,
        clientTier: String = "STANDARD",
    ): List<BigDecimal> = coroutineScope {
        validateArguments(fallbackRate, clientTier)

        val feePolicy = repository.getFeePolicy(clientTier)
        val feeMultiplier = BigDecimal.ONE.add(feePolicy.feePercent())

        requests
            .map { req ->
                async(LoomDispatcher) {
                    // findExchangeRate позначено @Nullable, тому Kotlin бачить тип BigDecimal?.
                    // Без оператора Елвіса наступний рядок не скомпілюється.
                    val rate: BigDecimal = repository.findExchangeRate(
                        req.sourceCurrency(),
                        req.targetCurrency(),
                    ) ?: fallbackRate

                    val baseAmount = req.amount().multiply(rate)
                    baseAmount.multiply(feeMultiplier)
                }
            }
            .awaitAll()
    }

    /** Зупиняє пул віртуальних потоків. Повторний виклик безпечний. */
    override fun close() {
        LoomDispatcher.close()
    }

    private fun validateArguments(fallbackRate: BigDecimal, clientTier: String) {
        require(fallbackRate.signum() > 0) { "Fallback rate must be positive, got: $fallbackRate" }
        require(clientTier.isNotBlank()) { "Client tier must not be blank" }
    }
}