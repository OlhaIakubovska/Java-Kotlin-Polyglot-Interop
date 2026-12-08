package ua.kpi.comsys.java;

import ua.kpi.comsys.polyglot.java.ConversionRequest;
import ua.kpi.comsys.polyglot.java.JavaRateRepository;
import ua.kpi.comsys.polyglot.kotlin.CurrencyRiskProcessor;
import ua.kpi.comsys.polyglot.kotlin.JavaRateRepositoryExtensionsKt;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Java 25 клієнт, що демонструє двосторонній інтероп із Kotlin:
 * Java records через межу ABI, статичний виклик Kotlin extension-функції через клас *Kt,
 * асинхронний фасад із параметрами за замовчуванням (@JvmOverloads),
 * статичну фабрику без .Companion (@JvmStatic) та обробку винятків (@Throws).
 */
public class HybridApp {

    public static void main(String[] args) {
        System.out.println("=== Java 25 - Kotlin Polyglot Interop Application ===");

        // 1. Java-репозиторій.
        var repo = new JavaRateRepository();

        // 2. Kotlin extension-функція як статичний метод згенерованого класу *Kt.
        String badge = JavaRateRepositoryExtensionsKt.formattedHeader(repo);
        System.out.println("Extension Result: " + badge);

        List<ConversionRequest> requests = List.of(
                new ConversionRequest("USD", "UAH", new BigDecimal("100.00")),
                new ConversionRequest("EUR", "USD", new BigDecimal("250.50")),
                new ConversionRequest("GBP", "UAH", new BigDecimal("40.00")),
                // Пари UAH->EUR у репозиторії немає: Kotlin підставить fallbackRate.
                new ConversionRequest("UAH", "EUR", new BigDecimal("1000.00")));

        // 3. Kotlin-сервіс; try-with-resources закриває пул віртуальних потоків.
        try (var service = new CurrencyRiskProcessor(repo)) {

            // 4. Асинхронний фасад з аргументами за замовчуванням:
            //    fallbackRate = 1, clientTier = CurrencyRiskProcessor.DEFAULT_CLIENT_TIER.
            long start = System.nanoTime();
            CompletableFuture<List<BigDecimal>> future = service.convertBatchAsync(requests);

            var result = future.join();
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            System.out.println("Processed result; " + result);
            printDetails(requests, result);
            System.out.println("Batch of " + requests.size() + " requests took " + elapsedMs
                    + " ms (each repository call blocks for 150-250 ms)");

            // Інше перевантаження: явний fallbackRate і рівень клієнта.
            var vipResult = service
                    .convertBatchAsync(requests, new BigDecimal("0.021"), "VIP")
                    .join();
            System.out.println("VIP result with explicit fallback rate: " + vipResult);
        }

        // 5. Статична фабрика (@JvmStatic) і обробка винятку з контракту @Throws.
        try (var service = CurrencyRiskProcessor.withDefaultRepository()) {
            service.convertBatchAsync(requests, BigDecimal.ZERO);
        } catch (IllegalArgumentException e) {
            System.out.println("Rejected invalid call: " + e.getMessage());
        }
    }

    private static void printDetails(List<ConversionRequest> requests, List<BigDecimal> results) {
        for (int i = 0; i < requests.size(); i++) {
            ConversionRequest request = requests.get(i);
            System.out.printf("  %s %s -> %s %s%n",
                    request.amount(), request.sourceCurrency(),
                    results.get(i).setScale(2, RoundingMode.HALF_UP), request.targetCurrency());
        }
    }
}