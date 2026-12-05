package dev.vineel.plancalc.core.quote;

import dev.vineel.plancalc.core.eligibility.EligibilityResult;

import java.util.Objects;
import java.util.Optional;

/**
 * Outcome of a quote request.
 *
 * @param ageOnEffectiveDate applicant age in completed years on the effective date
 * @param eligibility        all eligibility findings
 * @param premiumQuote       pricing, present only when the request is eligible
 */
public record QuoteResult(int ageOnEffectiveDate, EligibilityResult eligibility, PremiumQuote premiumQuote) {

    public QuoteResult {
        Objects.requireNonNull(eligibility, "eligibility");
        if (eligibility.eligible() != (premiumQuote != null)) {
            throw new IllegalArgumentException("A premium must be present exactly when the request is eligible");
        }
    }

    public boolean eligible() {
        return eligibility.eligible();
    }

    public Optional<PremiumQuote> pricing() {
        return Optional.ofNullable(premiumQuote);
    }
}
