package ua.kpi.comsys.polyglot.java;

import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Низькорівневий репозиторій курсів валют.
 *
 * <p>Імітує блокуючий запит до бази даних. Набір курсів задається при створенні
 * і далі не змінюється, тому один екземпляр можна безпечно використовувати
 * з багатьох потоків (зокрема віртуальних) одночасно.
 */
public class JavaRateRepository {

    public static final String MODULE_CODE = "FX-RISK-25";

    private static final int MIN_LATENCY_MS = 150;
    private static final int MAX_LATENCY_MS = 250;

    /** Ключ: "FROM->TO", значення: скільки одиниць TO коштує одна одиниця FROM. */
    private final Map<String, BigDecimal> rates;

    public JavaRateRepository() {
        // Демонстраційні курси; незмінна мапа гарантує потокобезпечне читання.
        this.rates = Map.of(
                key("USD", "UAH"), new BigDecimal("41.50"),
                key("EUR", "UAH"), new BigDecimal("48.30"),
                key("GBP", "UAH"), new BigDecimal("55.20"),
                key("PLN", "UAH"), new BigDecimal("11.40"),
                key("EUR", "USD"), new BigDecimal("1.16"),
                key("USD", "EUR"), new BigDecimal("0.86"),
                key("UAH", "USD"), new BigDecimal("0.0241"));
    }

    /**
     * Шукає курс обміну.
     *
     * @return курс або {@code null}, якщо пара валют невідома
     * @throws IllegalStateException якщо потік перервали під час «запиту до БД»
     */
    public @Nullable BigDecimal findExchangeRate(String from, String to) {
        Objects.requireNonNull(from, "Source currency required");
        Objects.requireNonNull(to, "Target currency required");

        simulateDatabaseLatency();

        if (from.equals(to)) {
            return BigDecimal.ONE;
        }
        return rates.get(key(from, to));
    }

    // This method will never return NULL
    // Argument should not be NULL
    public RateFeePolicy getFeePolicy(String clientTier) {
        // implementation should stay as is
        return new RateFeePolicy(new BigDecimal("0.01"), "VIP".equalsIgnoreCase(clientTier));
    }

    private static void simulateDatabaseLatency() {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextInt(MIN_LATENCY_MS, MAX_LATENCY_MS + 1));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Rate lookup interrupted", e);
        }
    }

    private static String key(String from, String to) {
        return from + "->" + to;
    }
}