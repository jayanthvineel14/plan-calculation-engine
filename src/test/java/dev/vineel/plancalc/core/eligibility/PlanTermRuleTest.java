package dev.vineel.plancalc.core.eligibility;

import dev.vineel.plancalc.core.plan.PlanCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static dev.vineel.plancalc.core.CoreFixtures.codes;
import static dev.vineel.plancalc.core.CoreFixtures.context;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PlanTermRuleTest {

    private final PlanTermRule rule = new PlanTermRule();

    @ParameterizedTest(name = "{0} {1}-year term at age {2} -> [{3}]")
    @CsvSource({
            "STANDARD, 1, 30, ''",
            "STANDARD, 3, 30, ''",
            "STANDARD, 2, 30, TERM_NOT_OFFERED",
            "STANDARD, 4, 30, TERM_NOT_OFFERED",
            "STANDARD, 5, 64, ''",
            "STANDARD, 5, 65, TERM_AGE_LIMIT",
            "STANDARD, 3, 65, ''",
            "STANDARD, 5, 72, TERM_AGE_LIMIT",
            "SENIOR, 1, 80, ''",
            "SENIOR, 3, 70, ''",
            "SENIOR, 5, 60, TERM_NOT_OFFERED",
            "SENIOR, 5, 70, TERM_NOT_OFFERED|TERM_AGE_LIMIT"
    })
    void checksOfferedTermsAndLongTermAgeLimit(PlanCode plan, int term, int age, String expectedCodes) {
        assertEquals(expectedCodes, codes(rule.evaluate(context(plan, age, "50000", term))));
    }

    @Test
    void explainsBothFailures() {
        List<EligibilityFinding> findings = rule.evaluate(context(PlanCode.SENIOR, 70, "50000", 5));
        assertEquals("Plan SENIOR does not offer a 5-year term. Offered terms: [1, 3].", findings.get(0).message());
        assertEquals("Terms of 5 years or more are only available to applicants under 65; "
                + "age on the effective date is 70.", findings.get(1).message());
    }

    @Test
    void limitsAreConfigurable() {
        PlanTermRule strict = new PlanTermRule(3, 60);
        assertEquals("TERM_AGE_LIMIT", codes(strict.evaluate(context(PlanCode.STANDARD, 60, "50000", 3))));
        assertEquals("", codes(strict.evaluate(context(PlanCode.STANDARD, 59, "50000", 3))));
        assertThrows(IllegalArgumentException.class, () -> new PlanTermRule(0, 65));
    }
}
