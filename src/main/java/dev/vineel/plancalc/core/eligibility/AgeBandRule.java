package dev.vineel.plancalc.core.eligibility;

import dev.vineel.plancalc.core.plan.PlanDefinition;

import java.util.List;

/** The applicant's age on the effective date must fall inside the plan's issue-age band. */
public final class AgeBandRule implements EligibilityRule {

    @Override
    public List<EligibilityFinding> evaluate(EligibilityContext context) {
        PlanDefinition plan = context.plan();
        int age = context.ageOnEffectiveDate();
        if (age < plan.minIssueAge()) {
            return List.of(new EligibilityFinding(ReasonCode.AGE_BELOW_MINIMUM,
                    "Age " + age + " on the effective date is below the minimum issue age of "
                            + plan.minIssueAge() + " for plan " + plan.code() + "."));
        }
        if (age > plan.maxIssueAge()) {
            return List.of(new EligibilityFinding(ReasonCode.AGE_ABOVE_MAXIMUM,
                    "Age " + age + " on the effective date is above the maximum issue age of "
                            + plan.maxIssueAge() + " for plan " + plan.code() + "."));
        }
        return List.of();
    }
}
