package ua.kpi.comsys.polyglot.java;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Запит на конвертацію суми з однієї валюти в іншу.
 *
 * @param sourceCurrency ISO 4217 код вихідної валюти (3 великі літери, наприклад "USD")
 * @param targetCurrency ISO 4217 код цільової валюти
 * @param amount         сума, строго більша за нуль
 */
public record ConversionRequest(String sourceCurrency, String targetCurrency, BigDecimal amount) {

    private static final Pattern CURRENCY_CODE = Pattern.compile("[A-Z]{3}");

    public ConversionRequest {
        Objects.requireNonNull(sourceCurrency, "Source currency required");
        Objects.requireNonNull(targetCurrency, "Target currency required");
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        requireCurrencyCode("Source", sourceCurrency);
        requireCurrencyCode("Target", targetCurrency);
    }

    private static void requireCurrencyCode(String field, String code) {
        if (!CURRENCY_CODE.matcher(code).matches()) {
            throw new IllegalArgumentException(
                    field + " currency must be a 3-letter uppercase ISO 4217 code, got: " + code);
        }
    }
}