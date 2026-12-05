package dev.vineel.plancalc.core.billing;

import java.time.LocalDate;
import java.util.Objects;

/** Payments a fixed number of days apart, starting on the effective date. */
public abstract class FixedIntervalBillingStrategy implements BillingStrategy {

    private final BillingFrequency frequency;
    private final int installmentCount;
    private final int intervalDays;

    protected FixedIntervalBillingStrategy(BillingFrequency frequency, int installmentCount, int intervalDays) {
        this.frequency = Objects.requireNonNull(frequency, "frequency");
        if (installmentCount < 1 || intervalDays < 1) {
            throw new IllegalArgumentException("installmentCount and intervalDays must be positive");
        }
        this.installmentCount = installmentCount;
        this.intervalDays = intervalDays;
    }

    @Override
    public final BillingFrequency frequency() {
        return frequency;
    }

    @Override
    public final int installmentCount() {
        return installmentCount;
    }

    @Override
    public final LocalDate dueDate(LocalDate effectiveDate, int index) {
        InstallmentIndex.check(index, installmentCount);
        return effectiveDate.plusDays((long) intervalDays * index);
    }
}
