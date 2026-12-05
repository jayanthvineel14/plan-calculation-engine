package dev.vineel.plancalc.core.eligibility;

import dev.vineel.plancalc.core.money.Money;
import dev.vineel.plancalc.core.plan.PlanDefinition;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Facts the eligibility rules work on.
 *
 * @param plan               limits of the requested plan
 * @param ageOnEffectiveDate applicant age in completed years on the effective date
 * @param coverageAmount     requested coverage
 * @param termYears          requested plan term
 * @param effectiveDate      date the coverage starts
 * @param asOfDate           date the request is evaluated (today for new quotes)
 */
public record EligibilityContext(
        PlanDefinition plan,
        int ageOnEffectiveDate,
        BigDecimal coverageAmount,
        int termYears,
        LocalDate effectiveDate,
        LocalDate asOfDate) {

    public EligibilityContext {
        Objects.requireNonNull(plan, "plan");
        coverageAmount = Money.requireNonNegativeCents(coverageAmount, "coverageAmount");
        Objects.requireNonNull(effectiveDate, "effectiveDate");
        Objects.requireNonNull(asOfDate, "asOfDate");
    }
}
