package dev.vineel.plancalc.core.billing;

/** Fifty-two payments, seven days apart. */
public final class WeeklyBillingStrategy extends FixedIntervalBillingStrategy {

    public WeeklyBillingStrategy() {
        super(BillingFrequency.WEEKLY, 52, 7);
    }
}
