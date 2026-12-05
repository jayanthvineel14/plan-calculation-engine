package dev.vineel.plancalc.core.proration;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Prorated premium adjustment for a mid-term change.
 *
 * @param period        policy year the change falls in
 * @param changeDate    first day the new annual premium applies
 * @param daysInPeriod  actual length of the policy year in days (365 or 366)
 * @param daysRemaining days from the change date (inclusive) to the end of the period
 * @param adjustment    amount to charge (positive) or credit (negative), rounded to cents
 */
public record Proration(
        PolicyPeriod period,
        LocalDate changeDate,
        long daysInPeriod,
        long daysRemaining,
        BigDecimal adjustment) {
}
