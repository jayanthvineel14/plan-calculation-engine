package dev.vineel.plancalc.core.eligibility;

import dev.vineel.plancalc.core.plan.PlanCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static dev.vineel.plancalc.core.CoreFixtures.codes;
import static dev.vineel.plancalc.core.CoreFixtures.context;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CoverageLimitRuleTest {

    private final CoverageLimitRule rule = new CoverageLimitRule();

    @ParameterizedTest(name = "{0} coverage {1} -> [{2}]")
    @CsvSource({
            "STANDARD, 9999.99, COVERAGE_BELOW_MINIMUM",
            "STANDARD, 10000, ''",
            "STANDARD, 500000.00, ''",
            "STANDARD, 500000.01, HEALTH_QUESTIONNAIRE_REQUIRED",
            "STANDARD, 1000000, HEALTH_QUESTIONNAIRE_REQUIRED",
            "STANDARD, 1000000.01, COVERAGE_ABOVE_MAXIMUM",
            "SENIOR, 4999.99, COVERAGE_BELOW_MINIMUM",
            "SENIOR, 5000, ''",
            "SENIOR, 100000, ''",
            "SENIOR, 100000.01, HEALTH_QUESTIONNAIRE_REQUIRED",
            "SENIOR, 250000, HEALTH_QUESTIONNAIRE_REQUIRED",
            "SENIOR, 250000.01, COVERAGE_ABOVE_MAXIMUM",
            "SENIOR, 0, COVERAGE_BELOW_MINIMUM"
    })
    void checksCoverageLimitsAndQuestionnaireThreshold(PlanCode plan, String coverage, String expectedCodes) {
        assertEquals(expectedCodes, codes(rule.evaluate(context(plan, 60, coverage, 1))));
    }

    @Test
    void questionnaireIsAFlagNotAFailure() {
        List<EligibilityFinding> findings = rule.evaluate(context(PlanCode.STANDARD, 40, "750000", 1));
        assertEquals(Severity.FLAG, findings.get(0).severity());
        assertEquals("Coverage above 500000.00 requires a health questionnaire for plan STANDARD.",
                findings.get(0).message());
    }

    @Test
    void explainsLimitFailures() {
        assertEquals("Coverage 9999.99 is below the minimum of 10000.00 for plan STANDARD.",
                rule.evaluate(context(PlanCode.STANDARD, 40, "9999.99", 1)).get(0).message());
        assertEquals("Coverage 250000.01 is above the maximum of 250000.00 for plan SENIOR.",
                rule.evaluate(context(PlanCode.SENIOR, 60, "250000.01", 1)).get(0).message());
    }
}
