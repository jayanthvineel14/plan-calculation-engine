package dev.vineel.plancalc.core.eligibility;

import dev.vineel.plancalc.core.plan.PlanCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static dev.vineel.plancalc.core.CoreFixtures.codes;
import static dev.vineel.plancalc.core.CoreFixtures.context;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EligibilityEvaluatorTest {

    private static final LocalDate AS_OF = LocalDate.of(2026, 5, 1);

    @Test
    void reportsEveryFailureInRuleOrder() {
        EligibilityResult result = EligibilityEvaluator.forNewBusiness().evaluate(
                context(PlanCode.STANDARD, 73, "2000000", 5, AS_OF.minusDays(1), AS_OF));

        assertFalse(result.eligible());
        assertEquals("AGE_ABOVE_MAXIMUM|COVERAGE_ABOVE_MAXIMUM|TERM_AGE_LIMIT|EFFECTIVE_DATE_IN_PAST",
                codes(result.failures()));
        assertEquals("", codes(result.flags()));
    }

    @Test
    void flagsDoNotBlockAQuote() {
        EligibilityResult result = EligibilityEvaluator.forNewBusiness().evaluate(
                context(PlanCode.STANDARD, 40, "600000", 3, AS_OF.plusDays(10), AS_OF));

        assertTrue(result.eligible());
        assertEquals("", codes(result.failures()));
        assertEquals("HEALTH_QUESTIONNAIRE_REQUIRED", codes(result.flags()));
    }

    @Test
    void flagsAreReportedEvenWhenAnotherRuleFails() {
        EligibilityResult result = EligibilityEvaluator.forNewBusiness().evaluate(
                context(PlanCode.STANDARD, 70, "600000", 1, AS_OF, AS_OF));

        assertFalse(result.eligible());
        assertEquals("AGE_ABOVE_MAXIMUM|HEALTH_QUESTIONNAIRE_REQUIRED", codes(result.findings()));
    }

    @Test
    void coverageChangeRulesIgnoreTheEffectiveDateWindow() {
        EligibilityResult result = EligibilityEvaluator.forCoverageChange().evaluate(
                context(PlanCode.STANDARD, 40, "300000", 3, LocalDate.of(2024, 1, 15), AS_OF));

        assertTrue(result.eligible());
        assertEquals("", codes(result.findings()));
    }

    @Test
    void runsCustomRulesInTheGivenOrder() {
        EligibilityRule first = c -> List.of(new EligibilityFinding(ReasonCode.TERM_NOT_OFFERED, "first"));
        EligibilityRule second = c -> List.of();
        EligibilityRule third = c -> List.of(new EligibilityFinding(ReasonCode.AGE_BELOW_MINIMUM, "third"));

        EligibilityResult result = new EligibilityEvaluator(List.of(first, second, third))
                .evaluate(context(PlanCode.STANDARD, 40, "50000", 1));

        assertEquals("TERM_NOT_OFFERED|AGE_BELOW_MINIMUM", codes(result.findings()));
    }

    @Test
    void needsAtLeastOneRule() {
        assertThrows(IllegalArgumentException.class, () -> new EligibilityEvaluator(List.of()));
    }

    @Test
    void resultIsImmutable() {
        EligibilityResult result = new EligibilityResult(List.of());
        assertThrows(UnsupportedOperationException.class,
                () -> result.findings().add(new EligibilityFinding(ReasonCode.AGE_BELOW_MINIMUM, "x")));
    }
}
