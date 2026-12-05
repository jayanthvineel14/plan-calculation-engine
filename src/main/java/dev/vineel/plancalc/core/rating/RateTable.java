package dev.vineel.plancalc.core.rating;

import dev.vineel.plancalc.core.plan.PlanCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * One version of the rates, in force from {@code effectiveFrom} until the next version starts.
 *
 * @param effectiveFrom first effective date this version applies to
 * @param termFactors   multiplier per plan term in years
 * @param bandsByPlan   contiguous, non-overlapping age bands per plan, sorted by age
 */
public record RateTable(
        LocalDate effectiveFrom,
        Map<Integer, BigDecimal> termFactors,
        Map<PlanCode, List<AgeBand>> bandsByPlan) {

    public RateTable {
        Objects.requireNonNull(effectiveFrom, "effectiveFrom");
        termFactors = copyTermFactors(termFactors, effectiveFrom);
        bandsByPlan = copyBands(bandsByPlan, effectiveFrom);
    }

    /** Band containing {@code age} for the given plan, if any. */
    public Optional<AgeBand> bandFor(PlanCode plan, int age) {
        return bands(plan).stream().filter(band -> band.contains(age)).findFirst();
    }

    /** Bands of a plan, or an empty list when the plan is not rated in this version. */
    public List<AgeBand> bands(PlanCode plan) {
        return bandsByPlan.getOrDefault(plan, List.of());
    }

    public Optional<BigDecimal> termFactor(int termYears) {
        return Optional.ofNullable(termFactors.get(termYears));
    }

    private static Map<Integer, BigDecimal> copyTermFactors(Map<Integer, BigDecimal> source, LocalDate version) {
        Objects.requireNonNull(source, "termFactors");
        if (source.isEmpty()) {
            throw new IllegalArgumentException("Rate table " + version + " has no term factors");
        }
        Map<Integer, BigDecimal> copy = new TreeMap<>();
        source.forEach((term, factor) -> {
            if (term == null || term < 1) {
                throw new IllegalArgumentException("Rate table " + version + " has an invalid term: " + term);
            }
            if (factor == null || factor.signum() <= 0) {
                throw new IllegalArgumentException(
                        "Rate table " + version + " has a non-positive factor for term " + term);
            }
            copy.put(term, factor);
        });
        return Collections.unmodifiableMap(copy);
    }

    private static Map<PlanCode, List<AgeBand>> copyBands(Map<PlanCode, List<AgeBand>> source, LocalDate version) {
        Objects.requireNonNull(source, "bandsByPlan");
        if (source.isEmpty()) {
            throw new IllegalArgumentException("Rate table " + version + " has no plans");
        }
        Map<PlanCode, List<AgeBand>> copy = new EnumMap<>(PlanCode.class);
        source.forEach((plan, bands) -> {
            Objects.requireNonNull(plan, "plan");
            if (bands == null || bands.isEmpty()) {
                throw new IllegalArgumentException("Rate table " + version + " has no bands for " + plan);
            }
            List<AgeBand> sorted = new ArrayList<>(bands);
            sorted.sort(Comparator.comparingInt(AgeBand::minAge));
            for (int i = 1; i < sorted.size(); i++) {
                AgeBand previous = sorted.get(i - 1);
                AgeBand current = sorted.get(i);
                if (current.minAge() != previous.maxAge() + 1) {
                    throw new IllegalArgumentException("Rate table " + version + " has overlapping or missing ages for "
                            + plan + " between " + previous.maxAge() + " and " + current.minAge());
                }
            }
            copy.put(plan, List.copyOf(sorted));
        });
        return Collections.unmodifiableMap(copy);
    }
}
