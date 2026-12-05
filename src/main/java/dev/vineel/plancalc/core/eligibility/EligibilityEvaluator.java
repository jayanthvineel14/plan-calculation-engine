package dev.vineel.plancalc.core.eligibility;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Runs every configured rule and collects all findings. */
public final class EligibilityEvaluator {

    private final List<EligibilityRule> rules;

    public EligibilityEvaluator(List<? extends EligibilityRule> rules) {
        this.rules = List.copyOf(Objects.requireNonNull(rules, "rules"));
        if (this.rules.isEmpty()) {
            throw new IllegalArgumentException("At least one eligibility rule is required");
        }
    }

    /** Rules for a new policy: issue age, coverage limits, plan term and effective date window. */
    public static EligibilityEvaluator forNewBusiness() {
        return new EligibilityEvaluator(List.of(
                new AgeBandRule(),
                new CoverageLimitRule(),
                new PlanTermRule(),
                new EffectiveDateWindowRule()));
    }

    /**
     * Rules for a coverage change on an in-force policy. The effective date window does not apply because
     * the policy has already started.
     */
    public static EligibilityEvaluator forCoverageChange() {
        return new EligibilityEvaluator(List.of(
                new AgeBandRule(),
                new CoverageLimitRule(),
                new PlanTermRule()));
    }

    public EligibilityResult evaluate(EligibilityContext context) {
        Objects.requireNonNull(context, "context");
        List<EligibilityFinding> findings = new ArrayList<>();
        for (EligibilityRule rule : rules) {
            findings.addAll(rule.evaluate(context));
        }
        return new EligibilityResult(findings);
    }
}
