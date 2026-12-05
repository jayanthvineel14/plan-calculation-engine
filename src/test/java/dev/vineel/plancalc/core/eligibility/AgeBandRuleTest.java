package dev.vineel.plancalc.core.eligibility;

import dev.vineel.plancalc.core.plan.PlanCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static dev.vineel.plancalc.core.CoreFixtures.codes;
import static dev.vineel.plancalc.core.CoreFixtures.context;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AgeBandRuleTest {

    private final AgeBandRule rule = new AgeBandRule();

    @ParameterizedTest(name = "{0} age {1} -> [{2}]")
    @CsvSource({
            "STANDARD, 0, AGE_BELOW_MINIMUM",
            "STANDARD, 17, AGE_BELOW_MINIMUM",
            "STANDARD, 18, ''",
            "STANDARD, 69, ''",
            "STANDARD, 70, AGE_ABOVE_MAXIMUM",
            "SENIOR, 49, AGE_BELOW_MINIMUM",
            "SENIOR, 50, ''",
            "SENIOR, 85, ''",
            "SENIOR, 86, AGE_ABOVE_MAXIMUM"
    })
    void checksIssueAgeBandOfThePlan(PlanCode plan, int age, String expectedCodes) {
        assertEquals(expectedCodes, codes(rule.evaluate(context(plan, age, "50000", 1))));
    }

    @Test
    void explainsTheFailure() {
        List<EligibilityFinding> findings = rule.evaluate(context(PlanCode.STANDARD, 17, "50000", 1));
        assertEquals("Age 17 on the effective date is below the minimum issue age of 18 for plan STANDARD.",
                findings.get(0).message());
        assertEquals(Severity.FAILURE, findings.get(0).severity());

        findings = rule.evaluate(context(PlanCode.SENIOR, 86, "50000", 1));
        assertEquals("Age 86 on the effective date is above the maximum issue age of 85 for plan SENIOR.",
                findings.get(0).message());
    }
}
