package dev.vineel.plancalc.core.rating;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Result of rating a request.
 *
 * @param rateTableEffectiveFrom version of the rate table that was used
 * @param ratePerThousand        annual rate per 1,000 of coverage for the applicant's age band
 * @param termFactor             multiplier for the plan term
 * @param annualPremium          annual premium rounded to cents
 */
public record RatedPremium(
        LocalDate rateTableEffectiveFrom,
        BigDecimal ratePerThousand,
        BigDecimal termFactor,
        BigDecimal annualPremium) {
}
