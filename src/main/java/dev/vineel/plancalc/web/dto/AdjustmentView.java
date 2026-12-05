package dev.vineel.plancalc.web.dto;

import dev.vineel.plancalc.core.quote.CoverageChangeQuote;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Pricing of an eligible coverage change.
 *
 * @param currency               ISO currency code
 * @param rateTableEffectiveFrom rate table version, locked to the policy effective date
 * @param currentAnnualPremium   annual premium before the change
 * @param newAnnualPremium       annual premium after the change
 * @param periodStart            start of the policy year containing the change date
 * @param periodEnd              end (exclusive) of that policy year
 * @param daysInPeriod           365, or 366 for a leap policy year
 * @param daysRemaining          days from the change date (inclusive) to the end of the policy year
 * @param proratedAdjustment     amount to charge (positive) or credit (negative)
 */
public record AdjustmentView(
        String currency,
        LocalDate rateTableEffectiveFrom,
        BigDecimal currentAnnualPremium,
        BigDecimal newAnnualPremium,
        LocalDate periodStart,
        LocalDate periodEnd,
        long daysInPeriod,
        long daysRemaining,
        BigDecimal proratedAdjustment) {

    static AdjustmentView from(CoverageChangeQuote quote) {
        return new AdjustmentView(
                quote.currency(),
                quote.rateTableEffectiveFrom(),
                quote.currentAnnualPremium(),
                quote.newAnnualPremium(),
                quote.proration().period().start(),
                quote.proration().period().end(),
                quote.proration().daysInPeriod(),
                quote.proration().daysRemaining(),
                quote.proration().adjustment());
    }
}
