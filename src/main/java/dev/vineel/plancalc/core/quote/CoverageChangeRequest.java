package dev.vineel.plancalc.core.quote;

import dev.vineel.plancalc.core.money.Money;
import dev.vineel.plancalc.core.plan.PlanCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Request to price a coverage change on an in-force policy.
 *
 * @param dateOfBirth           insured's date of birth
 * @param planCode              plan of the policy
 * @param termYears             plan term in years
 * @param policyEffectiveDate   date the policy started; fixes the issue age and the rate table version
 * @param currentCoverageAmount coverage before the change
 * @param newCoverageAmount     coverage after the change
 * @param changeDate            first day of the new coverage
 */
public record CoverageChangeRequest(
        LocalDate dateOfBirth,
        PlanCode planCode,
        int termYears,
        LocalDate policyEffectiveDate,
        BigDecimal currentCoverageAmount,
        BigDecimal newCoverageAmount,
        LocalDate changeDate) {

    public CoverageChangeRequest {
        Objects.requireNonNull(dateOfBirth, "dateOfBirth");
        Objects.requireNonNull(planCode, "planCode");
        if (termYears < 1) {
            throw new IllegalArgumentException("termYears must be at least 1");
        }
        Objects.requireNonNull(policyEffectiveDate, "policyEffectiveDate");
        currentCoverageAmount = Money.requireNonNegativeCents(currentCoverageAmount, "currentCoverageAmount");
        newCoverageAmount = Money.requireNonNegativeCents(newCoverageAmount, "newCoverageAmount");
        Objects.requireNonNull(changeDate, "changeDate");
    }
}
