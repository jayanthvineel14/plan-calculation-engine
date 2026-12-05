package dev.vineel.plancalc.core.proration;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * A half-open date range {@code [start, end)}.
 *
 * @param start first day of the period
 * @param end   first day after the period
 */
public record PolicyPeriod(LocalDate start, LocalDate end) {

    public PolicyPeriod {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("Period end " + end + " must be after its start " + start);
        }
    }

    /**
     * The policy year that contains {@code date}: from the anniversary on or before {@code date} up to the next
     * anniversary. Anniversaries are computed from the policy effective date with {@link LocalDate#plusYears},
     * so a policy that starts on 29 February has its anniversary on 28 February in non-leap years.
     *
     * @throws IllegalArgumentException if {@code date} is before {@code policyEffectiveDate}
     */
    public static PolicyPeriod policyYearContaining(LocalDate policyEffectiveDate, LocalDate date) {
        Objects.requireNonNull(policyEffectiveDate, "policyEffectiveDate");
        Objects.requireNonNull(date, "date");
        if (date.isBefore(policyEffectiveDate)) {
            throw new IllegalArgumentException("Date " + date + " is before the policy effective date "
                    + policyEffectiveDate);
        }
        long years = ChronoUnit.YEARS.between(policyEffectiveDate, date);
        LocalDate start = policyEffectiveDate.plusYears(years);
        LocalDate end = policyEffectiveDate.plusYears(years + 1);
        // Whole years are counted against the original day of month, but an anniversary that was clamped from
        // 29 February to 28 February is reached a day earlier. Move forward when the date is already on or past
        // the next anniversary.
        while (!date.isBefore(end)) {
            years++;
            start = end;
            end = policyEffectiveDate.plusYears(years + 1);
        }
        return new PolicyPeriod(start, end);
    }

    /** Number of days in the period: 365, or 366 for a policy year that runs through a leap day. */
    public long lengthInDays() {
        return ChronoUnit.DAYS.between(start, end);
    }

    public boolean contains(LocalDate date) {
        return !date.isBefore(start) && date.isBefore(end);
    }
}
