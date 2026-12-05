package dev.vineel.plancalc.core.quote;

import dev.vineel.plancalc.core.billing.InstallmentSchedule;
import dev.vineel.plancalc.core.rating.RatedPremium;

import java.util.Objects;

/**
 * Priced part of an eligible quote.
 *
 * @param currency ISO currency code of all amounts
 * @param premium  rating details and annual premium
 * @param schedule installments for the first policy year; they add up to the annual premium
 */
public record PremiumQuote(String currency, RatedPremium premium, InstallmentSchedule schedule) {

    public PremiumQuote {
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(premium, "premium");
        Objects.requireNonNull(schedule, "schedule");
    }
}
