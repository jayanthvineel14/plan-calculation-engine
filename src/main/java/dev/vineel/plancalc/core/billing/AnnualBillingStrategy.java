package dev.vineel.plancalc.core.billing;

import java.time.LocalDate;

/** One payment of the full annual premium on the effective date. */
public final class AnnualBillingStrategy implements BillingStrategy {

    @Override
    public BillingFrequency frequency() {
        return BillingFrequency.ANNUAL;
    }

    @Override
    public int installmentCount() {
        return 1;
    }

    @Override
    public LocalDate dueDate(LocalDate effectiveDate, int index) {
        InstallmentIndex.check(index, installmentCount());
        return effectiveDate;
    }
}
