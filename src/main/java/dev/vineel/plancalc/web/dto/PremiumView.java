package dev.vineel.plancalc.web.dto;

import dev.vineel.plancalc.core.billing.BillingFrequency;
import dev.vineel.plancalc.core.quote.PremiumQuote;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Pricing part of an eligible quote.
 *
 * @param currency               ISO currency code
 * @param rateTableEffectiveFrom version of the rate table used
 * @param ratePerThousand        annual rate per 1,000 of coverage
 * @param termFactor             multiplier for the plan term
 * @param annualPremium          annual premium; the installments add up to it exactly
 * @param billingFrequency       billing frequency of the schedule
 * @param installmentCount       number of installments
 * @param installments           payment schedule for the first policy year
 */
public record PremiumView(
        String currency,
        LocalDate rateTableEffectiveFrom,
        BigDecimal ratePerThousand,
        BigDecimal termFactor,
        BigDecimal annualPremium,
        BillingFrequency billingFrequency,
        int installmentCount,
        List<InstallmentView> installments) {

    static PremiumView from(PremiumQuote quote) {
        return new PremiumView(
                quote.currency(),
                quote.premium().rateTableEffectiveFrom(),
                quote.premium().ratePerThousand(),
                quote.premium().termFactor(),
                quote.premium().annualPremium(),
                quote.schedule().frequency(),
                quote.schedule().count(),
                quote.schedule().installments().stream().map(InstallmentView::from).toList());
    }
}
