package dev.vineel.plancalc.core.quote;

import dev.vineel.plancalc.core.proration.Proration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Priced part of an eligible coverage change.
 *
 * @param currency               ISO currency code of all amounts
 * @param rateTableEffectiveFrom rate table version, locked to the policy effective date
 * @param currentAnnualPremium   annual premium for the current coverage
 * @param newAnnualPremium       annual premium for the new coverage
 * @param proration              prorated adjustment for the rest of the policy year
 */
public record CoverageChangeQuote(
        String currency,
        LocalDate rateTableEffectiveFrom,
        BigDecimal currentAnnualPremium,
        BigDecimal newAnnualPremium,
        Proration proration) {

    public CoverageChangeQuote {
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(rateTableEffectiveFrom, "rateTableEffectiveFrom");
        Objects.requireNonNull(currentAnnualPremium, "currentAnnualPremium");
        Objects.requireNonNull(newAnnualPremium, "newAnnualPremium");
        Objects.requireNonNull(proration, "proration");
    }
}
