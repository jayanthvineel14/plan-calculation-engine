package dev.vineel.plancalc.core.proration;

import dev.vineel.plancalc.core.money.Money;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Prorates the difference between two annual premiums by the days remaining in the policy year.
 *
 * <pre>
 *   adjustment = round_half_even( (newAnnual - currentAnnual) x daysRemaining / daysInPeriod )
 * </pre>
 *
 * The day count is actual/actual: {@code daysInPeriod} is the real length of the policy year, so a year that
 * runs through 29 February uses 366 days. The change date itself is charged at the new premium.
 */
public final class ProrationCalculator {

    public Proration prorate(PolicyPeriod period, LocalDate changeDate, BigDecimal currentAnnualPremium,
            BigDecimal newAnnualPremium) {
        Objects.requireNonNull(period, "period");
        Objects.requireNonNull(changeDate, "changeDate");
        BigDecimal current = Money.requireNonNegativeCents(currentAnnualPremium, "currentAnnualPremium");
        BigDecimal proposed = Money.requireNonNegativeCents(newAnnualPremium, "newAnnualPremium");
        if (!period.contains(changeDate)) {
            throw new IllegalArgumentException("Change date " + changeDate + " is outside the period "
                    + period.start() + " to " + period.end());
        }
        long daysInPeriod = period.lengthInDays();
        long daysRemaining = ChronoUnit.DAYS.between(changeDate, period.end());
        BigDecimal adjustment = proposed.subtract(current)
                .multiply(BigDecimal.valueOf(daysRemaining))
                .divide(BigDecimal.valueOf(daysInPeriod), Money.SCALE, Money.ROUNDING);
        return new Proration(period, changeDate, daysInPeriod, daysRemaining, adjustment);
    }
}
