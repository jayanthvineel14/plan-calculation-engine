package dev.vineel.plancalc.core.rating;

import dev.vineel.plancalc.core.CoreFixtures;
import dev.vineel.plancalc.core.plan.PlanCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PremiumCalculatorTest {

    private final PremiumCalculator calculator = new PremiumCalculator(CoreFixtures.productionRates());

    @ParameterizedTest(name = "{0} age {1}, {2} over {3}y from {4} -> {5}")
    @CsvSource({
            // 250000 x 2.2105 / 1000 = 552.625, a tie: HALF_EVEN keeps the even cent
            "STANDARD, 40, 250000, 1, 2026-02-01, 552.62",
            // 30000 x 0.9805 / 1000 = 29.415, a tie that rounds up to the even cent
            "STANDARD, 25, 30000, 1, 2027-02-01, 29.42",
            // 200000 x 1.2275 x 1.07 / 1000 = 262.685
            "STANDARD, 35, 200000, 5, 2024-02-29, 262.68",
            "STANDARD, 56, 300000, 3, 2026-08-31, 1447.06",
            "SENIOR, 77, 60000, 1, 2028-02-29, 1884.00",
            "SENIOR, 73, 100001, 3, 2026-06-10, 2136.29",
            "STANDARD, 33, 500000.01, 1, 2026-04-15, 634.50"
    })
    void computesAnnualPremium(PlanCode plan, int age, BigDecimal coverage, int term, LocalDate date,
            BigDecimal expected) {
        assertEquals(expected, calculator.annualPremium(plan, age, coverage, term, date).annualPremium());
    }

    @Test
    void roundsOnlyOnce() {
        // Exact: 10000 x 2.2105 x 1.04 / 1000 = 22.9892 -> 22.99.
        // Rounding the base premium first (22.105 -> 22.10) and then applying the factor would give 22.98.
        RatedPremium premium = calculator.annualPremium(
                PlanCode.STANDARD, 40, new BigDecimal("10000"), 3, LocalDate.of(2026, 2, 1));
        assertEquals(new BigDecimal("22.99"), premium.annualPremium());
    }

    @Test
    void reportsTheRatingInputs() {
        RatedPremium premium = calculator.annualPremium(
                PlanCode.STANDARD, 44, new BigDecimal("220000"), 3, LocalDate.of(2026, 9, 14));
        assertEquals(LocalDate.of(2025, 7, 1), premium.rateTableEffectiveFrom());
        assertEquals(new BigDecimal("2.2105"), premium.ratePerThousand());
        assertEquals(new BigDecimal("1.04"), premium.termFactor());
        assertEquals(new BigDecimal("505.76"), premium.annualPremium());
    }

    @Test
    void failsWhenNoRateApplies() {
        assertThrows(RateUnavailableException.class, () -> calculator.annualPremium(
                PlanCode.STANDARD, 17, new BigDecimal("10000"), 1, LocalDate.of(2026, 2, 1)));
        assertThrows(RateUnavailableException.class, () -> calculator.annualPremium(
                PlanCode.STANDARD, 40, new BigDecimal("10000"), 2, LocalDate.of(2026, 2, 1)));
        assertThrows(RateUnavailableException.class, () -> calculator.annualPremium(
                PlanCode.STANDARD, 40, new BigDecimal("10000"), 1, LocalDate.of(2023, 6, 1)));
    }

    @Test
    void rejectsCoverageWithFractionsOfACent() {
        assertThrows(IllegalArgumentException.class, () -> calculator.annualPremium(
                PlanCode.STANDARD, 40, new BigDecimal("10000.001"), 1, LocalDate.of(2026, 2, 1)));
    }
}
