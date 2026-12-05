package dev.vineel.plancalc.core.eligibility;

import java.util.List;

/**
 * A single, independent eligibility check.
 *
 * <p>Rules are stateless and must not depend on each other: the evaluator always runs all of them so the
 * caller receives every reason a request fails, not only the first one.
 */
@FunctionalInterface
public interface EligibilityRule {

    /** Returns the findings for this rule, or an empty list when the rule passes without remarks. */
    List<EligibilityFinding> evaluate(EligibilityContext context);
}
