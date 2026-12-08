package ua.kpi.comsys.polyglot.kotlin

import java.math.BigDecimal
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.future.future
import ua.kpi.comsys.polyglot.java.ConversionRequest
import ua.kpi.comsys.polyglot.java.JavaRateRepository

/**
 * Сервіс пакетної мультивалютної конвертації з урахуванням комісії.
 *
 * Кожен запит обробляється в окремій корутині на [LoomDispatcher], тобто на власному
 * віртуальному потоці Java 25. Блокуючі виклики репозиторію виконуються паралельно,
 * і час пакета близький до часу найповільнішого запиту, а не до їхньої суми.
 *
 * Для Java-клієнтів є фасад [convertBatchAsync], що повертає [CompletableFuture].
 * Сервіс володіє пулом віртуальних потоків, тому його треба закривати ([close]).
 */
class CurrencyRiskProcessor(
    private val repository: JavaRateRepository,
) : AutoCloseable {

    /** Диспатчер корутин поверх віртуальних потоків (назва за специфікацією). */
    @Suppress("PropertyName")
    private val LoomDispatcher: ExecutorCoroutineDispatcher =
        Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()

    /**
     * Область для корутин, запущених фасадом. SupervisorJob: збій одного пакета
     * не скасовує інші пакети, запущені тим самим сервісом.
     */
    private val scope = CoroutineScope(SupervisorJob() + LoomDispatcher)

    suspend fun processBatchConversions(
        requests: List<ConversionRequest>,
        fallbackRate: BigDecimal,
        clientTier: String = DEFAULT_CLIENT_TIER,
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

    /**
     * Java-friendly обгортка над [processBatchConversions].
     *
     * Завдяки [JvmOverloads] Java бачить три перевантаження:
     * `convertBatchAsync(requests)`, `convertBatchAsync(requests, fallbackRate)` і
     * `convertBatchAsync(requests, fallbackRate, clientTier)`.
     *
     * Аргументи перевіряються одразу, до запуску корутини, тому некоректний виклик
     * кидає [IllegalArgumentException] синхронно, а не всередині future.
     *
     * @throws IllegalArgumentException якщо fallbackRate не додатний або clientTier порожній
     */
    @JvmOverloads
    @Throws(IllegalArgumentException::class)
    fun convertBatchAsync(
        requests: List<ConversionRequest>,
        fallbackRate: BigDecimal = BigDecimal.ONE,
        clientTier: String = DEFAULT_CLIENT_TIER,
    ): CompletableFuture<List<BigDecimal>> {
        validateArguments(fallbackRate, clientTier)
        return scope.future {
            processBatchConversions(requests, fallbackRate, clientTier)
        }
    }

    /**
     * Скасовує незавершені пакети та зупиняє пул віртуальних потоків.
     * Повторний виклик безпечний.
     */
    override fun close() {
        scope.cancel()
        LoomDispatcher.close()
    }

    private fun validateArguments(fallbackRate: BigDecimal, clientTier: String) {
        require(fallbackRate.signum() > 0) { "Fallback rate must be positive, got: $fallbackRate" }
        require(clientTier.isNotBlank()) { "Client tier must not be blank" }
    }

    companion object {
        /** Рівень клієнта за замовчуванням; у Java це static final поле. */
        const val DEFAULT_CLIENT_TIER: String = "STANDARD"

        /**
         * Фабрика зі стандартним репозиторієм.
         * Завдяки [JvmStatic] у Java: `CurrencyRiskProcessor.withDefaultRepository()`,
         * без звернення до `CurrencyRiskProcessor.Companion`.
         */
        @JvmStatic
        fun withDefaultRepository(): CurrencyRiskProcessor = CurrencyRiskProcessor(JavaRateRepository())
    }
}