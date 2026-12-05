package dev.vineel.plancalc.core.plan;

import dev.vineel.plancalc.core.money.Money;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Underwriting limits of a plan.
 *
 * @param code                         plan identifier
 * @param minIssueAge                  youngest age accepted on the effective date
 * @param maxIssueAge                  oldest age accepted on the effective date
 * @param minCoverage                  smallest coverage amount offered
 * @param maxCoverage                  largest coverage amount offered
 * @param healthQuestionnaireThreshold coverage above this amount needs a health questionnaire
 * @param offeredTermYears             plan terms that can be selected, in years
 */
public record PlanDefinition(
        PlanCode code,
        int minIssueAge,
        int maxIssueAge,
        BigDecimal minCoverage,
        BigDecimal maxCoverage,
        BigDecimal healthQuestionnaireThreshold,
        Set<Integer> offeredTermYears) {

    public PlanDefinition {
        Objects.requireNonNull(code, "code");
        if (minIssueAge < 0 || maxIssueAge < minIssueAge) {
            throw new IllegalArgumentException("Invalid issue ages " + minIssueAge + ".." + maxIssueAge + " for " + code);
        }
        minCoverage = Money.requireNonNegativeCents(minCoverage, "minCoverage");
        maxCoverage = Money.requireNonNegativeCents(maxCoverage, "maxCoverage");
        healthQuestionnaireThreshold = Money.requireNonNegativeCents(
                healthQuestionnaireThreshold, "healthQuestionnaireThreshold");
        if (minCoverage.compareTo(maxCoverage) > 0
                || healthQuestionnaireThreshold.compareTo(minCoverage) < 0
                || healthQuestionnaireThreshold.compareTo(maxCoverage) > 0) {
            throw new IllegalArgumentException("Coverage limits of " + code
                    + " must satisfy min <= questionnaire threshold <= max");
        }
        Objects.requireNonNull(offeredTermYears, "offeredTermYears");
        if (offeredTermYears.isEmpty() || offeredTermYears.stream().anyMatch(t -> t == null || t < 1)) {
            throw new IllegalArgumentException("Offered terms of " + code + " must be positive and non-empty");
        }
        offeredTermYears = Collections.unmodifiableSortedSet(new TreeSet<>(offeredTermYears));
    }

    /** Whether the plan can be issued with the given term. */
    public boolean offersTerm(int termYears) {
        return offeredTermYears.contains(termYears);
    }
}
