package dev.vineel.plancalc.core.billing;

import java.time.LocalDate;

/**
 * Twelve payments on the anniversary day of each month.
 *
 * <p>When a month is shorter than the anniversary day the payment falls on the last day of that month, and the
 * next month returns to the anniversary day: a policy effective 31 January is billed on 29 February in a leap
 * year (28 February otherwise), then 31 March, 30 April, and so on.
 */
public final class MonthlyBillingStrategy implements BillingStrategy {

    private static final int INSTALLMENTS = 12;

    @Override
    public BillingFrequency frequency() {
        return BillingFrequency.MONTHLY;
    }

    @Override
    public int installmentCount() {
        return INSTALLMENTS;
    }

    @Override
    public LocalDate dueDate(LocalDate effectiveDate, int index) {
        InstallmentIndex.check(index, INSTALLMENTS);
        // plusMonths clamps to the last valid day of the target month. Adding to the effective date each time
        // (instead of to the previous due date) keeps the anniversary day after a short month.
        return effectiveDate.plusMonths(index);
    }
}
