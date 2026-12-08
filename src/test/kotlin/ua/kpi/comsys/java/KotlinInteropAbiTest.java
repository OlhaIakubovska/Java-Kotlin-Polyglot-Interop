package ua.kpi.comsys.java;

import org.junit.jupiter.api.Test;
import ua.kpi.comsys.polyglot.java.ConversionRequest;
import ua.kpi.comsys.polyglot.java.JavaRateRepository;
import ua.kpi.comsys.polyglot.kotlin.CurrencyRiskProcessor;
import ua.kpi.comsys.polyglot.kotlin.JavaRateRepositoryExtensionsKt;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

/** Перевіряє Kotlin-ABI так, як його бачить Java-клієнт. */
class KotlinInteropAbiTest {

    @Test
    void extensionFunctionIsStaticMethodOfKtClass() throws NoSuchMethodException {
        Method method = JavaRateRepositoryExtensionsKt.class
                .getMethod("formattedHeader", JavaRateRepository.class);

        assertTrue(Modifier.isStatic(method.getModifiers()));
        assertEquals("[PROVIDER: FX-RISK-25]",
                JavaRateRepositoryExtensionsKt.formattedHeader(new JavaRateRepository()));
    }

    @Test
    void jvmOverloadsGenerateThreeOverloadsDeclaringIllegalArgumentException()
            throws NoSuchMethodException {
        Class<?>[][] signatures = {
                {List.class},
                {List.class, BigDecimal.class},
                {List.class, BigDecimal.class, String.class},
        };
        for (Class<?>[] signature : signatures) {
            Method method = CurrencyRiskProcessor.class.getMethod("convertBatchAsync", signature);
            assertEquals(CompletableFuture.class, method.getReturnType());
            assertTrue(Arrays.asList(method.getExceptionTypes()).contains(IllegalArgumentException.class),
                    "missing throws clause in " + method);
        }
    }

    @Test
    void companionMembersAreAccessibleWithoutCompanion() throws ReflectiveOperationException {
        Method factory = CurrencyRiskProcessor.class.getMethod("withDefaultRepository");
        Field tier = CurrencyRiskProcessor.class.getField("DEFAULT_CLIENT_TIER");

        assertTrue(Modifier.isStatic(factory.getModifiers()));
        assertTrue(Modifier.isStatic(tier.getModifiers()));
        assertEquals("STANDARD", CurrencyRiskProcessor.DEFAULT_CLIENT_TIER);

        try (var processor = CurrencyRiskProcessor.withDefaultRepository()) {
            assertNotNull(processor);
        }
    }

    @Test
    void javaClientCallsFacadeWithDefaultArguments() {
        try (var service = new CurrencyRiskProcessor(new JavaRateRepository())) {
            List<BigDecimal> result = service.convertBatchAsync(List.of(
                    new ConversionRequest("USD", "UAH", new BigDecimal("100")),
                    new ConversionRequest("UAH", "EUR", new BigDecimal("1000")))).join();

            assertEquals(0, new BigDecimal("4191.50").compareTo(result.get(0)));
            assertEquals(0, new BigDecimal("1010").compareTo(result.get(1)));
        }
    }

    @Test
    void invalidArgumentsThrowSynchronously() {
        try (var service = new CurrencyRiskProcessor(new JavaRateRepository())) {
            assertThrows(IllegalArgumentException.class,
                    () -> service.convertBatchAsync(List.of(), BigDecimal.ZERO));
            assertThrows(IllegalArgumentException.class,
                    () -> service.convertBatchAsync(List.of(), BigDecimal.ONE, " "));
        }
    }
}