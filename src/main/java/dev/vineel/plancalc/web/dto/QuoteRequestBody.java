package dev.vineel.plancalc.web.dto;

import dev.vineel.plancalc.core.billing.BillingFrequency;
import dev.vineel.plancalc.core.plan.PlanCode;
import dev.vineel.plancalc.core.quote.QuoteRequest;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * JSON body of {@code POST /api/v1/quotes}. Bean Validation only checks the shape of the request; business
 * limits such as issue ages or the effective-date window are eligibility rules and are reported as reason codes.
 */
public record QuoteRequestBody(
        @NotNull(message = "is required")
        @Past(message = "must be in the past")
        LocalDate dateOfBirth,

        @NotNull(message = "is required")
        @Positive(message = "must be greater than zero")
        @Digits(integer = 9, fraction = 2, message = "must have at most 9 digits and 2 decimal places")
        BigDecimal coverageAmount,

        @NotNull(message = "is required")
        PlanCode planCode,

        @NotNull(message = "is required")
        @Min(value = 1, message = "must be between 1 and 5")
        @Max(value = 5, message = "must be between 1 and 5")
        Integer termYears,

        @NotNull(message = "is required")
        LocalDate effectiveDate,

        @NotNull(message = "is required")
        BillingFrequency billingFrequency) {

    public QuoteRequest toDomain() {
        return new QuoteRequest(dateOfBirth, coverageAmount, planCode, termYears, effectiveDate, billingFrequency);
    }
}
