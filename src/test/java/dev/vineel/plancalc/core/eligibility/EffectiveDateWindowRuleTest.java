package dev.vineel.plancalc.core.eligibility;

import dev.vineel.plancalc.core.plan.PlanCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static dev.vineel.plancalc.core.CoreFixtures.codes;
import static dev.vineel.plancalc.core.CoreFixtures.context;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EffectiveDateWindowRuleTest {

    private final EffectiveDateWindowRule rule = new EffectiveDateWindowRule();

    @ParameterizedTest(name = "quoted {0}, effective {1} -> [{2}]")
    @CsvSource({
            "2026-09-14, 2026-09-13, EFFECTIVE_DATE_IN_PAST",
            "2026-09-14, 2025-12-31, EFFECTIVE_DATE_IN_PAST",
            "2026-09-14, 2026-09-14, ''",
            "2026-09-14, 2026-11-13, ''",
            "2026-09-14, 2026-11-14, EFFECTIVE_DATE_TOO_FAR_AHEAD",
            "2028-01-01, 2028-03-01, ''",
            "2028-01-01, 2028-03-02, EFFECTIVE_DATE_TOO_FAR_AHEAD",
            "2027-12-15, 2028-02-13, ''",
            "2027-12-15, 2028-02-14, EFFECTIVE_DATE_TOO_FAR_AHEAD"
    })
    void effectiveDateMustBeTodayOrUpToSixtyDaysAhead(LocalDate asOf, LocalDate effective, String expectedCodes) {
        assertEquals(expectedCodes, codes(rule.evaluate(context(PlanCode.STANDARD, 40, "50000", 1, effective, asOf))));
    }

    @Test
    void explainsTheFailure() {
        LocalDate asOf = LocalDate.of(2026, 9, 14);
        assertEquals("Effective date 2026-09-13 is before the quote date 2026-09-14.",
                rule.evaluate(context(PlanCode.STANDARD, 40, "50000", 1, asOf.minusDays(1), asOf)).get(0).message());
        assertEquals("Effective date 2026-11-14 is more than 60 days after the quote date 2026-09-14.",
                rule.evaluate(context(PlanCode.STANDARD, 40, "50000", 1, asOf.plusDays(61), asOf)).get(0).message());
    }

    @Test
    void windowIsConfigurable() {
        EffectiveDateWindowRule sameDayOnly = new EffectiveDateWindowRule(0);
        LocalDate today = LocalDate.of(2026, 1, 1);
        assertEquals("", codes(sameDayOnly.evaluate(context(PlanCode.STANDARD, 40, "50000", 1, today, today))));
        assertEquals("EFFECTIVE_DATE_TOO_FAR_AHEAD",
                codes(sameDayOnly.evaluate(context(PlanCode.STANDARD, 40, "50000", 1, today.plusDays(1), today))));
        assertThrows(IllegalArgumentException.class, () -> new EffectiveDateWindowRule(-1));
    }
}
