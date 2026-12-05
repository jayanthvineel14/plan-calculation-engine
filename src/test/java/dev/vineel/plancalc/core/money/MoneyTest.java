package dev.vineel.plancalc.core.money;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MoneyTest {

    @ParameterizedTest(name = "{0} rounds to {1}")
    @CsvSource({
            "0.125, 0.12",
            "0.135, 0.14",
            "0.1250001, 0.13",
            "0.1249999, 0.12",
            "552.625, 552.62",
            "29.415, 29.42",
            "-0.125, -0.12",
            "-0.135, -0.14",
            "7, 7.00"
    })
    void roundsHalfEvenToCents(BigDecimal exact, BigDecimal expected) {
        assertEquals(expected, Money.roundToCents(exact));
    }

    @Test
    void requireCentsNormalisesScale() {
        assertEquals(new BigDecimal("10.00"), Money.requireCents(new BigDecimal("10"), "amount"));
        assertEquals(new BigDecimal("10.10"), Money.requireCents(new BigDecimal("10.1"), "amount"));
        assertEquals(new BigDecimal("10.00"), Money.requireCents(new BigDecimal("10.000"), "amount"));
        assertEquals(new BigDecimal("1000.00"), Money.requireCents(new BigDecimal("1E+3"), "amount"));
    }

    @Test
    void requireCentsRejectsFractionsOfACent() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> Money.requireCents(new BigDecimal("10.001"), "amount"));
        assertEquals("amount must not have more than 2 decimal places: 10.001", e.getMessage());
    }

    @Test
    void requireNonNegativeCentsRejectsNegativeAmounts() {
        assertThrows(IllegalArgumentException.class,
                () -> Money.requireNonNegativeCents(new BigDecimal("-0.01"), "amount"));
        assertEquals(new BigDecimal("0.00"), Money.requireNonNegativeCents(BigDecimal.ZERO, "amount"));
    }
}
