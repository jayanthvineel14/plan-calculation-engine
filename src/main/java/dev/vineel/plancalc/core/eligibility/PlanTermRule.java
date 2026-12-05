package dev.vineel.plancalc.core.eligibility;

import dev.vineel.plancalc.core.plan.PlanDefinition;

import java.util.ArrayList;
import java.util.List;

/**
 * The plan must offer the requested term, and long terms are limited by age: by default a term of five
 * years or more is only available to applicants younger than 65 on the effective date.
 *
 * <p>Both checks are reported independently, so a request can fail both of them at once.
 */
public final class PlanTermRule implements EligibilityRule {

    /** Shortest term, in years, that the age limit applies to. */
    public static final int DEFAULT_LONG_TERM_YEARS = 5;

    /** Applicants must be younger than this age to select a long term. */
    public static final int DEFAULT_LONG_TERM_AGE_LIMIT = 65;

    private final int longTermYears;
    private final int longTermAgeLimit;

    public PlanTermRule() {
        this(DEFAULT_LONG_TERM_YEARS, DEFAULT_LONG_TERM_AGE_LIMIT);
    }

    public PlanTermRule(int longTermYears, int longTermAgeLimit) {
        if (longTermYears < 1 || longTermAgeLimit < 1) {
            throw new IllegalArgumentException("Term and age limits must be positive");
        }
        this.longTermYears = longTermYears;
        this.longTermAgeLimit = longTermAgeLimit;
    }

    @Override
    public List<EligibilityFinding> evaluate(EligibilityContext context) {
        PlanDefinition plan = context.plan();
        int term = context.termYears();
        int age = context.ageOnEffectiveDate();
        List<EligibilityFinding> findings = new ArrayList<>(2);
        if (!plan.offersTerm(term)) {
            findings.add(new EligibilityFinding(ReasonCode.TERM_NOT_OFFERED,
                    "Plan " + plan.code() + " does not offer a " + term + "-year term. Offered terms: "
                            + plan.offeredTermYears() + "."));
        }
        if (term >= longTermYears && age >= longTermAgeLimit) {
            findings.add(new EligibilityFinding(ReasonCode.TERM_AGE_LIMIT,
                    "Terms of " + longTermYears + " years or more are only available to applicants under "
                            + longTermAgeLimit + "; age on the effective date is " + age + "."));
        }
        return findings;
    }
}
