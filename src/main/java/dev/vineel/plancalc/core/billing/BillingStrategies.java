package dev.vineel.plancalc.core.billing;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Lookup of the strategy for each {@link BillingFrequency}. */
public final class BillingStrategies {

    private final Map<BillingFrequency, BillingStrategy> byFrequency;

    /** Every frequency must have exactly one strategy. */
    public BillingStrategies(Collection<? extends BillingStrategy> strategies) {
        Objects.requireNonNull(strategies, "strategies");
        Map<BillingFrequency, BillingStrategy> map = new EnumMap<>(BillingFrequency.class);
        for (BillingStrategy strategy : strategies) {
            if (map.put(strategy.frequency(), strategy) != null) {
                throw new IllegalArgumentException("Duplicate billing strategy for " + strategy.frequency());
            }
        }
        for (BillingFrequency frequency : BillingFrequency.values()) {
            if (!map.containsKey(frequency)) {
                throw new IllegalArgumentException("Missing billing strategy for " + frequency);
            }
        }
        this.byFrequency = map;
    }

    public static BillingStrategies defaults() {
        return new BillingStrategies(List.of(
                new AnnualBillingStrategy(),
                new MonthlyBillingStrategy(),
                new BiWeeklyBillingStrategy(),
                new WeeklyBillingStrategy()));
    }

    public BillingStrategy forFrequency(BillingFrequency frequency) {
        return byFrequency.get(Objects.requireNonNull(frequency, "frequency"));
    }
}
