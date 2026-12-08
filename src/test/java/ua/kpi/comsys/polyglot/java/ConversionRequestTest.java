package ua.kpi.comsys.polyglot.java;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ConversionRequestTest {

    @Test
    void acceptsValidRequest() {
        assertDoesNotThrow(() -> new ConversionRequest("USD", "UAH", new BigDecimal("100.00")));
    }

    @Test
    void rejectsNullCurrencies() {
        assertThrows(NullPointerException.class,
                () -> new ConversionRequest(null, "UAH", BigDecimal.TEN));
        assertThrows(NullPointerException.class,
                () -> new ConversionRequest("USD", null, BigDecimal.TEN));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "-0.01"})
    void rejectsNonPositiveAmount(String amount) {
        assertThrows(IllegalArgumentException.class,
                () -> new ConversionRequest("USD", "UAH", new BigDecimal(amount)));
    }

    @Test
    void rejectsNullAmount() {
        assertThrows(IllegalArgumentException.class,
                () -> new ConversionRequest("USD", "UAH", null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "US", "USDT", "usd", "U5D"})
    void rejectsInvalidCurrencyCode(String code) {
        assertThrows(IllegalArgumentException.class,
                () -> new ConversionRequest(code, "UAH", BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class,
                () -> new ConversionRequest("USD", code, BigDecimal.TEN));
    }
}