package dev.vineel.plancalc.web.dto;

import dev.vineel.plancalc.core.plan.PlanCode;
import dev.vineel.plancalc.core.quote.CoverageChangeRequest;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

/** JSON body of {@code POST /api/v1/quotes/coverage-change}. */
public record CoverageChangeRequestBody(
        @NotNull(message = "is required")
        @Past(message = "must be in the past")
        LocalDate dateOfBirth,

        @NotNull(message = "is required")
        PlanCode planCode,

        @NotNull(message = "is required")
        @Min(value = 1, message = "must be between 1 and 5")
        @Max(value = 5, message = "must be between 1 and 5")
        Integer termYears,

        @NotNull(message = "is required")
        LocalDate policyEffectiveDate,

        @NotNull(message = "is required")
        @Positive(message = "must be greater than zero")
        @Digits(integer = 9, fraction = 2, message = "must have at most 9 digits and 2 decimal places")
        BigDecimal currentCoverageAmount,

        @NotNull(message = "is required")
        @Positive(message = "must be greater than zero")
        @Digits(integer = 9, fraction = 2, message = "must have at most 9 digits and 2 decimal places")
        BigDecimal newCoverageAmount,

        @NotNull(message = "is required")
        LocalDate changeDate) {

    public CoverageChangeRequest toDomain() {
        return new CoverageChangeRequest(dateOfBirth, planCode, termYears, policyEffectiveDate,
                currentCoverageAmount, newCoverageAmount, changeDate);
    }
}
