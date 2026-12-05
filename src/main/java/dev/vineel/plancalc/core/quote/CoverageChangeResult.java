package dev.vineel.plancalc.core.quote;

import dev.vineel.plancalc.core.eligibility.EligibilityResult;

import java.util.Objects;
import java.util.Optional;

/**
 * Outcome of a coverage change request.
 *
 * @param ageOnEffectiveDate insured's age on the policy effective date (the issue age)
 * @param eligibility        findings for the new coverage
 * @param changeQuote        pricing, present only when the change is eligible
 */
public record CoverageChangeResult(
        int ageOnEffectiveDate,
        EligibilityResult eligibility,
        CoverageChangeQuote changeQuote) {

    public CoverageChangeResult {
        Objects.requireNonNull(eligibility, "eligibility");
        if (eligibility.eligible() != (changeQuote != null)) {
            throw new IllegalArgumentException("Pricing must be present exactly when the change is eligible");
        }
    }

    public boolean eligible() {
        return eligibility.eligible();
    }

    public Optional<CoverageChangeQuote> pricing() {
        return Optional.ofNullable(changeQuote);
    }
}
