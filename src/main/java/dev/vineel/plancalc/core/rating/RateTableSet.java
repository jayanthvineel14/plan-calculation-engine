package dev.vineel.plancalc.core.rating;

import dev.vineel.plancalc.core.plan.PlanCatalog;
import dev.vineel.plancalc.core.plan.PlanDefinition;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Effective-dated history of rate tables.
 *
 * <p>The table used for a request is the one with the latest {@code effectiveFrom} on or before the
 * request's effective date.
 */
public final class RateTableSet {

    private final String currency;
    private final NavigableMap<LocalDate, RateTable> tables;

    public RateTableSet(String currency, Collection<RateTable> tables) {
        Objects.requireNonNull(currency, "currency");
        if (currency.isBlank()) {
            throw new IllegalArgumentException("currency must not be blank");
        }
        Objects.requireNonNull(tables, "tables");
        if (tables.isEmpty()) {
            throw new IllegalArgumentException("At least one rate table is required");
        }
        NavigableMap<LocalDate, RateTable> byDate = new TreeMap<>();
        for (RateTable table : tables) {
            if (byDate.put(table.effectiveFrom(), table) != null) {
                throw new IllegalArgumentException("Duplicate rate table effective " + table.effectiveFrom());
            }
        }
        this.currency = currency;
        this.tables = byDate;
    }

    public String currency() {
        return currency;
    }

    /** All versions, oldest first. */
    public List<RateTable> tables() {
        return List.copyOf(tables.values());
    }

    /**
     * Rate table in force on {@code date}.
     *
     * @throws RateUnavailableException if {@code date} is before the first table
     */
    public RateTable tableFor(LocalDate date) {
        Objects.requireNonNull(date, "date");
        Map.Entry<LocalDate, RateTable> entry = tables.floorEntry(date);
        if (entry == null) {
            throw new RateUnavailableException("No rate table is in force on " + date
                    + "; the earliest table starts on " + tables.firstKey() + ".");
        }
        return entry.getValue();
    }

    /**
     * Checks that every version rates every issue age and offered term of every plan in the catalog.
     * Called at start-up so that a gap in the rate file fails fast instead of failing a quote later.
     *
     * @throws IllegalStateException describing the first gap found
     */
    public void verifyCovers(PlanCatalog catalog) {
        Objects.requireNonNull(catalog, "catalog");
        for (RateTable table : tables.values()) {
            for (PlanDefinition plan : catalog.all()) {
                List<AgeBand> bands = table.bands(plan.code());
                if (bands.isEmpty()
                        || bands.get(0).minAge() > plan.minIssueAge()
                        || bands.get(bands.size() - 1).maxAge() < plan.maxIssueAge()) {
                    throw new IllegalStateException("Rate table " + table.effectiveFrom() + " does not rate "
                            + plan.code() + " ages " + plan.minIssueAge() + " to " + plan.maxIssueAge());
                }
                for (int term : plan.offeredTermYears()) {
                    if (table.termFactor(term).isEmpty()) {
                        throw new IllegalStateException("Rate table " + table.effectiveFrom()
                                + " has no factor for the " + term + "-year term of " + plan.code());
                    }
                }
            }
        }
    }
}
