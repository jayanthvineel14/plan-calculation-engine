package dev.vineel.plancalc.core.plan;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlanCatalogTest {

    @Test
    void defaultCatalogDefinesEveryPlan() {
        PlanCatalog catalog = PlanCatalog.defaultCatalog();

        PlanDefinition standard = catalog.get(PlanCode.STANDARD);
        assertEquals(18, standard.minIssueAge());
        assertEquals(69, standard.maxIssueAge());
        assertEquals(new BigDecimal("10000.00"), standard.minCoverage());
        assertEquals(new BigDecimal("1000000.00"), standard.maxCoverage());
        assertEquals(new BigDecimal("500000.00"), standard.healthQuestionnaireThreshold());
        assertEquals("[1, 3, 5]", standard.offeredTermYears().toString());

        PlanDefinition senior = catalog.get(PlanCode.SENIOR);
        assertEquals(50, senior.minIssueAge());
        assertEquals(85, senior.maxIssueAge());
        assertTrue(senior.offersTerm(3));
        assertFalse(senior.offersTerm(5));
        assertEquals(2, catalog.all().size());
    }

    @Test
    void rejectsDuplicateAndMissingPlans() {
        PlanDefinition standard = PlanCatalog.defaultCatalog().get(PlanCode.STANDARD);
        assertThrows(IllegalArgumentException.class, () -> new PlanCatalog(List.of(standard)));
        assertThrows(IllegalArgumentException.class, () -> new PlanCatalog(List.of(standard, standard)));
    }

    @Test
    void validatesLimits() {
        assertThrows(IllegalArgumentException.class, () -> plan(30, 20, "1000", "5000", "3000", Set.of(1)));
        assertThrows(IllegalArgumentException.class, () -> plan(20, 30, "5000", "1000", "3000", Set.of(1)));
        assertThrows(IllegalArgumentException.class, () -> plan(20, 30, "1000", "5000", "6000", Set.of(1)));
        assertThrows(IllegalArgumentException.class, () -> plan(20, 30, "1000", "5000", "3000", Set.of()));
        assertThrows(IllegalArgumentException.class, () -> plan(20, 30, "1000", "5000", "3000", Set.of(0)));
        assertThrows(IllegalArgumentException.class, () -> plan(20, 30, "1000.001", "5000", "3000", Set.of(1)));
    }

    @Test
    void offeredTermsAreImmutable() {
        PlanDefinition plan = plan(20, 30, "1000", "5000", "3000", Set.of(3, 1));
        assertThrows(UnsupportedOperationException.class, () -> plan.offeredTermYears().add(5));
    }

    private static PlanDefinition plan(int minAge, int maxAge, String min, String max, String threshold,
            Set<Integer> terms) {
        return new PlanDefinition(PlanCode.STANDARD, minAge, maxAge, new BigDecimal(min), new BigDecimal(max),
                new BigDecimal(threshold), terms);
    }
}
