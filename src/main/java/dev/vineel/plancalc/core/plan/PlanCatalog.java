package dev.vineel.plancalc.core.plan;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Underwriting limits for every {@link PlanCode}. */
public final class PlanCatalog {

    private final Map<PlanCode, PlanDefinition> plans;

    /**
     * Creates a catalog. Every plan code must be defined exactly once so that lookups cannot fail
     * at quote time.
     */
    public PlanCatalog(Collection<PlanDefinition> definitions) {
        Objects.requireNonNull(definitions, "definitions");
        Map<PlanCode, PlanDefinition> byCode = new EnumMap<>(PlanCode.class);
        for (PlanDefinition definition : definitions) {
            if (byCode.put(definition.code(), definition) != null) {
                throw new IllegalArgumentException("Duplicate plan definition for " + definition.code());
            }
        }
        for (PlanCode code : PlanCode.values()) {
            if (!byCode.containsKey(code)) {
                throw new IllegalArgumentException("Missing plan definition for " + code);
            }
        }
        this.plans = Collections.unmodifiableMap(byCode);
    }

    /**
     * The sample catalog used by the service. All figures are fictional.
     *
     * <ul>
     *   <li>STANDARD: ages 18 to 69, coverage 10,000 to 1,000,000, questionnaire above 500,000, terms 1, 3 and 5 years.</li>
     *   <li>SENIOR: ages 50 to 85, coverage 5,000 to 250,000, questionnaire above 100,000, terms 1 and 3 years.</li>
     * </ul>
     */
    public static PlanCatalog defaultCatalog() {
        return new PlanCatalog(List.of(
                new PlanDefinition(PlanCode.STANDARD, 18, 69,
                        new BigDecimal("10000"), new BigDecimal("1000000"), new BigDecimal("500000"),
                        Set.of(1, 3, 5)),
                new PlanDefinition(PlanCode.SENIOR, 50, 85,
                        new BigDecimal("5000"), new BigDecimal("250000"), new BigDecimal("100000"),
                        Set.of(1, 3))));
    }

    public PlanDefinition get(PlanCode code) {
        return plans.get(Objects.requireNonNull(code, "code"));
    }

    public Collection<PlanDefinition> all() {
        return plans.values();
    }
}
