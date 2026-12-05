package dev.vineel.plancalc.core.quote;

import dev.vineel.plancalc.core.billing.BillingFrequency;
import dev.vineel.plancalc.core.money.Money;
import dev.vineel.plancalc.core.plan.PlanCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Request for a new-business quote.
 *
 * @param dateOfBirth      applicant date of birth
 * @param coverageAmount   requested coverage, at most two decimal places
 * @param planCode         plan to quote
 * @param termYears        plan term in years
 * @param effectiveDate    date coverage would start
 * @param billingFrequency how the premium is collected
 */
public record QuoteRequest(
        LocalDate dateOfBirth,
        BigDecimal coverageAmount,
        PlanCode planCode,
        int termYears,
        LocalDate effectiveDate,
        BillingFrequency billingFrequency) {

    public QuoteRequest {
        Objects.requireNonNull(dateOfBirth, "dateOfBirth");
        coverageAmount = Money.requireNonNegativeCents(coverageAmount, "coverageAmount");
        Objects.requireNonNull(planCode, "planCode");
        if (termYears < 1) {
            throw new IllegalArgumentException("termYears must be at least 1");
        }
        Objects.requireNonNull(effectiveDate, "effectiveDate");
        Objects.requireNonNull(billingFrequency, "billingFrequency");
    }
}
