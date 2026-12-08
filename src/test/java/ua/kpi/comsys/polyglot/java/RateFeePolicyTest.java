package ua.kpi.comsys.polyglot.java;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RateFeePolicyTest {

    @Test
    void acceptsFeeWithinRange() {
        assertDoesNotThrow(() -> new RateFeePolicy(BigDecimal.ZERO, false));
        assertDoesNotThrow(() -> new RateFeePolicy(new BigDecimal("0.99"), true));
    }

    @Test
    void rejectsNullFee() {
        assertThrows(NullPointerException.class, () -> new RateFeePolicy(null, false));
    }

    @Test
    void rejectsFeeOutOfRange() {
        assertThrows(IllegalArgumentException.class,
                () -> new RateFeePolicy(new BigDecimal("-0.01"), false));
        assertThrows(IllegalArgumentException.class,
                () -> new RateFeePolicy(BigDecimal.ONE, false));
    }
}