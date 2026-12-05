package dev.vineel.plancalc.core.rating;

import dev.vineel.plancalc.core.CoreFixtures;
import dev.vineel.plancalc.core.plan.PlanCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateTableSetTest {

    private final RateTableSet rates = CoreFixtures.productionRates();

    @ParameterizedTest(name = "{0} uses the table effective {1}")
    @CsvSource({
            "2024-01-01, 2024-01-01",
            "2025-06-30, 2024-01-01",
            "2025-07-01, 2025-07-01",
            "2026-12-31, 2025-07-01",
            "2027-01-01, 2027-01-01",
            "2099-12-31, 2027-01-01"
    })
    void selectsLatestTableOnOrBeforeTheDate(LocalDate date, LocalDate expectedVersion) {
        assertEquals(expectedVersion, rates.tableFor(date).effectiveFrom());
    }

    @Test
    void failsBeforeTheFirstTable() {
        RateUnavailableException e = assertThrows(RateUnavailableException.class,
                () -> rates.tableFor(LocalDate.of(2023, 12, 31)));
        assertEquals("No rate table is in force on 2023-12-31; the earliest table starts on 2024-01-01.",
                e.getMessage());
    }

    @Test
    void bandLookupIsInclusiveAtBothEnds() {
        RateTable table = rates.tableFor(LocalDate.of(2026, 1, 1));
        assertEquals(new BigDecimal("0.9475"), table.bandFor(PlanCode.STANDARD, 29).orElseThrow().ratePerThousand());
        assertEquals(new BigDecimal("1.2690"), table.bandFor(PlanCode.STANDARD, 30).orElseThrow().ratePerThousand());
        assertTrue(table.bandFor(PlanCode.STANDARD, 17).isEmpty());
        assertTrue(table.bandFor(PlanCode.STANDARD, 70).isEmpty());
        assertTrue(table.termFactor(2).isEmpty());
    }

    @Test
    void rejectsDuplicateOrMissingVersions() {
        RateTable table = table(LocalDate.of(2025, 1, 1), Map.of(1, new BigDecimal("1.00")), 18, 85);
        assertThrows(IllegalArgumentException.class, () -> new RateTableSet("CAD", List.of(table, table)));
        assertThrows(IllegalArgumentException.class, () -> new RateTableSet("CAD", List.of()));
        assertThrows(IllegalArgumentException.class, () -> new RateTableSet(" ", List.of(table)));
    }

    @Test
    void verifyCoversDetectsMissingAgesAndTerms() {
        Map<Integer, BigDecimal> allTerms = Map.of(1, BigDecimal.ONE, 3, BigDecimal.ONE, 5, BigDecimal.ONE);
        new RateTableSet("CAD", List.of(table(LocalDate.of(2025, 1, 1), allTerms, 18, 85)))
                .verifyCovers(CoreFixtures.CATALOG);

        RateTableSet missingAges = new RateTableSet("CAD",
                List.of(table(LocalDate.of(2025, 1, 1), allTerms, 20, 85)));
        IllegalStateException ages = assertThrows(IllegalStateException.class,
                () -> missingAges.verifyCovers(CoreFixtures.CATALOG));
        assertEquals("Rate table 2025-01-01 does not rate STANDARD ages 18 to 69", ages.getMessage());

        RateTableSet missingTerm = new RateTableSet("CAD",
                List.of(table(LocalDate.of(2025, 1, 1), Map.of(1, BigDecimal.ONE, 3, BigDecimal.ONE), 18, 85)));
        IllegalStateException terms = assertThrows(IllegalStateException.class,
                () -> missingTerm.verifyCovers(CoreFixtures.CATALOG));
        assertEquals("Rate table 2025-01-01 has no factor for the 5-year term of STANDARD", terms.getMessage());
    }

    @Test
    void rateTableRejectsGapsAndBadFactors() {
        Map<PlanCode, List<AgeBand>> gap = Map.of(PlanCode.STANDARD, List.of(
                new AgeBand(18, 29, BigDecimal.ONE), new AgeBand(31, 40, BigDecimal.ONE)));
        assertThrows(IllegalArgumentException.class,
                () -> new RateTable(LocalDate.of(2025, 1, 1), Map.of(1, BigDecimal.ONE), gap));
        Map<PlanCode, List<AgeBand>> ok = Map.of(PlanCode.STANDARD, List.of(new AgeBand(18, 29, BigDecimal.ONE)));
        assertThrows(IllegalArgumentException.class,
                () -> new RateTable(LocalDate.of(2025, 1, 1), Map.of(1, BigDecimal.ZERO), ok));
        assertThrows(IllegalArgumentException.class,
                () -> new RateTable(LocalDate.of(2025, 1, 1), Map.of(), ok));
        assertThrows(IllegalArgumentException.class, () -> new AgeBand(30, 29, BigDecimal.ONE));
    }

    /** One band per plan covering {@code minAge..maxAge}. */
    private static RateTable table(LocalDate from, Map<Integer, BigDecimal> factors, int minAge, int maxAge) {
        return new RateTable(from, factors, Map.of(
                PlanCode.STANDARD, List.of(new AgeBand(minAge, maxAge, BigDecimal.ONE)),
                PlanCode.SENIOR, List.of(new AgeBand(minAge, maxAge, BigDecimal.ONE))));
    }
}
