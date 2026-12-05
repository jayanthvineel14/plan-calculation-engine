package dev.vineel.plancalc.core.rating;

import dev.vineel.plancalc.core.money.Money;
import dev.vineel.plancalc.core.plan.PlanCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Computes annual premiums.
 *
 * <pre>
 *   annual premium = round_half_even( coverage x ratePerThousand / 1000 x termFactor )
 * </pre>
 *
 * The product is computed exactly with {@link BigDecimal} and rounded once, to cents.
 */
public final class PremiumCalculator {

    private final RateTableSet rates;

    public PremiumCalculator(RateTableSet rates) {
        this.rates = Objects.requireNonNull(rates, "rates");
    }

    /**
     * Rates a request.
     *
     * @param plan           plan to rate
     * @param age            age on the effective date, used to select the band
     * @param coverageAmount coverage in currency units, at most two decimal places
     * @param termYears      plan term in years
     * @param rateDate       date that selects the rate table version (the policy effective date)
     * @throws RateUnavailableException if no table, band or term factor applies
     */
    public RatedPremium annualPremium(PlanCode plan, int age, BigDecimal coverageAmount, int termYears,
            LocalDate rateDate) {
        Objects.requireNonNull(plan, "plan");
        BigDecimal coverage = Money.requireNonNegativeCents(coverageAmount, "coverageAmount");
        RateTable table = rates.tableFor(rateDate);
        AgeBand band = table.bandFor(plan, age).orElseThrow(() -> new RateUnavailableException(
                "No " + plan + " rate for age " + age + " in the rate table effective " + table.effectiveFrom() + "."));
        BigDecimal factor = table.termFactor(termYears).orElseThrow(() -> new RateUnavailableException(
                "No factor for a " + termYears + "-year term in the rate table effective "
                        + table.effectiveFrom() + "."));
        BigDecimal exact = coverage
                .multiply(band.ratePerThousand())
                .multiply(factor)
                .movePointLeft(3);
        return new RatedPremium(table.effectiveFrom(), band.ratePerThousand(), factor, Money.roundToCents(exact));
    }
}
