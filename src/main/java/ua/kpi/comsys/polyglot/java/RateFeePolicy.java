package ua.kpi.comsys.polyglot.java;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Політика комісії для рівня клієнта.
 *
 * @param feePercent частка комісії в діапазоні [0, 1) (наприклад, 0.01 означає 1%)
 * @param isVip      чи є клієнт VIP
 */
public record RateFeePolicy(BigDecimal feePercent, boolean isVip) {

    public RateFeePolicy {
        Objects.requireNonNull(feePercent, "Fee percent required");
        if (feePercent.signum() < 0 || feePercent.compareTo(BigDecimal.ONE) >= 0) {
            throw new IllegalArgumentException("Fee percent must be in [0, 1), got: " + feePercent);
        }
    }
}