package dev.vineel.plancalc.core.eligibility;

import dev.vineel.plancalc.core.plan.PlanDefinition;

import java.math.BigDecimal;
import java.util.List;

/**
 * Coverage must lie within the plan limits. Coverage above the plan's questionnaire threshold is accepted
 * but flagged, because it needs a health questionnaire before the policy can be issued.
 */
public final class CoverageLimitRule implements EligibilityRule {

    @Override
    public List<EligibilityFinding> evaluate(EligibilityContext context) {
        PlanDefinition plan = context.plan();
        BigDecimal coverage = context.coverageAmount();
        if (coverage.compareTo(plan.minCoverage()) < 0) {
            return List.of(new EligibilityFinding(ReasonCode.COVERAGE_BELOW_MINIMUM,
                    "Coverage " + coverage.toPlainString() + " is below the minimum of "
                            + plan.minCoverage().toPlainString() + " for plan " + plan.code() + "."));
        }
        if (coverage.compareTo(plan.maxCoverage()) > 0) {
            return List.of(new EligibilityFinding(ReasonCode.COVERAGE_ABOVE_MAXIMUM,
                    "Coverage " + coverage.toPlainString() + " is above the maximum of "
                            + plan.maxCoverage().toPlainString() + " for plan " + plan.code() + "."));
        }
        if (coverage.compareTo(plan.healthQuestionnaireThreshold()) > 0) {
            return List.of(new EligibilityFinding(ReasonCode.HEALTH_QUESTIONNAIRE_REQUIRED,
                    "Coverage above " + plan.healthQuestionnaireThreshold().toPlainString()
                            + " requires a health questionnaire for plan " + plan.code() + "."));
        }
        return List.of();
    }
}
