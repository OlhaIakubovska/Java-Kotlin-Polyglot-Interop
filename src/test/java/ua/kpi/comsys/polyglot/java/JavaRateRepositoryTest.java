package ua.kpi.comsys.polyglot.java;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class JavaRateRepositoryTest {

    private final JavaRateRepository repository = new JavaRateRepository();

    @Test
    void returnsRateForKnownPair() {
        assertEquals(new BigDecimal("41.50"), repository.findExchangeRate("USD", "UAH"));
    }

    @Test
    void returnsNullForUnknownPair() {
        assertNull(repository.findExchangeRate("UAH", "EUR"));
    }

    @Test
    void returnsOneForSameCurrency() {
        assertEquals(BigDecimal.ONE, repository.findExchangeRate("USD", "USD"));
    }

    @Test
    void blocksForAtLeastMinimumLatency() {
        long start = System.nanoTime();
        repository.findExchangeRate("USD", "UAH");
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;
        assertTrue(elapsedMs >= 149, "expected >= 150 ms, got " + elapsedMs);
    }

    @Test
    void rejectsNullArguments() {
        assertThrows(NullPointerException.class, () -> repository.findExchangeRate(null, "UAH"));
        assertThrows(NullPointerException.class, () -> repository.findExchangeRate("USD", null));
    }

    @Test
    void feePolicyIsOnePercentAndVipIsCaseInsensitive() {
        RateFeePolicy vip = repository.getFeePolicy("vip");
        RateFeePolicy standard = repository.getFeePolicy("STANDARD");

        assertEquals(new BigDecimal("0.01"), vip.feePercent());
        assertTrue(vip.isVip());
        assertFalse(standard.isVip());
    }

    @Test
    void moduleCodeIsExposedAsConstant() {
        assertEquals("FX-RISK-25", JavaRateRepository.MODULE_CODE);
    }
}