package dev.vineel.plancalc.core.proration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProrationCalculatorTest {

    private static final PolicyPeriod YEAR_365 = new PolicyPeriod(LocalDate.of(2026, 2, 1), LocalDate.of(2027, 2, 1));
    private static final PolicyPeriod YEAR_366 = new PolicyPeriod(LocalDate.of(2027, 6, 1), LocalDate.of(2028, 6, 1));

    private final ProrationCalculator calculator = new ProrationCalculator();

    @ParameterizedTest(name = "{0} -> {1} on {2}: {3} days left, adjustment {4}")
    @CsvSource({
            "552.62, 663.15, 2026-08-01, 184, 55.72",
            "552.62, 663.15, 2026-02-01, 365, 110.53",
            "552.62, 663.15, 2027-01-31, 1, 0.30",
            "552.62, 331.58, 2026-11-15, 78, -47.24",
            "552.62, 552.62, 2026-06-30, 216, 0.00"
    })
    void proratesOverA365DayYear(BigDecimal current, BigDecimal proposed, LocalDate change, long daysRemaining,
            BigDecimal expected) {
        Proration proration = calculator.prorate(YEAR_365, change, current, proposed);
        assertEquals(365, proration.daysInPeriod());
        assertEquals(daysRemaining, proration.daysRemaining());
        assertEquals(expected, proration.adjustment());
    }

    @Test
    void usesThreeHundredSixtySixDaysForALeapPolicyYear() {
        // 144.14 x 183 / 366 = 72.07 exactly
        Proration proration = calculator.prorate(YEAR_366, LocalDate.of(2027, 12, 1),
                new BigDecimal("480.48"), new BigDecimal("624.62"));
        assertEquals(366, proration.daysInPeriod());
        assertEquals(183, proration.daysRemaining());
        assertEquals(new BigDecimal("72.07"), proration.adjustment());
    }

    @Test
    void roundsTiesToEvenForChargesAndCredits() {
        // 7.21 x 183 / 366 = 3.605 -> 3.60 (HALF_UP would give 3.61)
        assertEquals(new BigDecimal("3.60"), calculator.prorate(YEAR_366, LocalDate.of(2027, 12, 1),
                new BigDecimal("240.24"), new BigDecimal("247.45")).adjustment());
        assertEquals(new BigDecimal("-3.60"), calculator.prorate(YEAR_366, LocalDate.of(2027, 12, 1),
                new BigDecimal("247.45"), new BigDecimal("240.24")).adjustment());
        // 1495.39 x 183 / 366 = 747.695 -> 747.70
        assertEquals(new BigDecimal("747.70"), calculator.prorate(YEAR_366, LocalDate.of(2027, 12, 1),
                new BigDecimal("1709.01"), new BigDecimal("3204.40")).adjustment());
    }

    @Test
    void rejectsChangeDatesOutsideThePeriod() {
        assertThrows(IllegalArgumentException.class, () -> calculator.prorate(YEAR_365, LocalDate.of(2027, 2, 1),
                BigDecimal.TEN, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> calculator.prorate(YEAR_365, LocalDate.of(2026, 1, 31),
                BigDecimal.TEN, BigDecimal.ONE));
    }

    @Test
    void rejectsPremiumsWithFractionsOfACent() {
        assertThrows(IllegalArgumentException.class, () -> calculator.prorate(YEAR_365, LocalDate.of(2026, 3, 1),
                new BigDecimal("1.001"), BigDecimal.ONE));
    }
}
