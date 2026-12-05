package dev.vineel.plancalc.core.billing;

/** Twenty-six payments, fourteen days apart. */
public final class BiWeeklyBillingStrategy extends FixedIntervalBillingStrategy {

    public BiWeeklyBillingStrategy() {
        super(BillingFrequency.BI_WEEKLY, 26, 14);
    }
}
