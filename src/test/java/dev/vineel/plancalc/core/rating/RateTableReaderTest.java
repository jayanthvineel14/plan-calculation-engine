package dev.vineel.plancalc.core.rating;

import dev.vineel.plancalc.core.CoreFixtures;
import dev.vineel.plancalc.core.plan.PlanCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RateTableReaderTest {

    private static final String VALID = """
            {
              "description": "test",
              "currency": "CAD",
              "versions": [
                {
                  "effectiveFrom": "2025-01-01",
                  "termFactors": { "1": 1, "3": 1.040 },
                  "plans": {
                    "STANDARD": [
                      { "minAge": 30, "maxAge": 49, "ratePerThousand": 2.5 },
                      { "minAge": 18, "maxAge": 29, "ratePerThousand": 1.2345 }
                    ]
                  }
                }
              ]
            }
            """;

    @Test
    void readsTheProductionRateFile() {
        RateTableSet rates = CoreFixtures.productionRates();

        assertEquals("CAD", rates.currency());
        assertEquals(3, rates.tables().size());
        RateTable first = rates.tables().get(0);
        assertEquals(LocalDate.of(2024, 1, 1), first.effectiveFrom());
        assertEquals(6, first.bands(PlanCode.STANDARD).size());
        assertEquals(6, first.bands(PlanCode.SENIOR).size());
        assertEquals(new BigDecimal("0.9150"), first.bandFor(PlanCode.STANDARD, 18).orElseThrow().ratePerThousand());
        assertEquals(new BigDecimal("1.07"), first.termFactor(5).orElseThrow());
        rates.verifyCovers(CoreFixtures.CATALOG);
    }

    @Test
    void normalisesScaleAndSortsBands() {
        RateTable table = RateTableReader.parse(VALID).tables().get(0);

        assertEquals(new BigDecimal("1.00"), table.termFactor(1).orElseThrow());
        assertEquals(new BigDecimal("1.04"), table.termFactor(3).orElseThrow());
        List<AgeBand> bands = table.bands(PlanCode.STANDARD);
        assertEquals(18, bands.get(0).minAge());
        assertEquals(new BigDecimal("1.2345"), bands.get(0).ratePerThousand());
        assertEquals(new BigDecimal("2.5000"), bands.get(1).ratePerThousand());
    }

    static Stream<Arguments> invalidDocuments() {
        return Stream.of(
                Arguments.of("\"currency\": \"CAD\"", "\"currency\": \"CAD\", \"extra\": 1",
                        "$ has an unknown key \"extra\""),
                Arguments.of("\"currency\": \"CAD\"", "\"currency\": \" \"",
                        "$.currency must be a non-blank string"),
                Arguments.of("1.2345", "1.23456",
                        "$.versions[0].plans.STANDARD[1].ratePerThousand must not have more than 4 decimal places: 1.23456"),
                Arguments.of("1.040", "1.045",
                        "$.versions[0].termFactors.3 must not have more than 2 decimal places: 1.045"),
                Arguments.of("\"minAge\": 30", "\"minAge\": 31",
                        "$.versions[0]: Rate table 2025-01-01 has overlapping or missing ages for STANDARD between 29 and 31"),
                Arguments.of("\"minAge\": 30", "\"minAge\": 29",
                        "$.versions[0]: Rate table 2025-01-01 has overlapping or missing ages for STANDARD between 29 and 29"),
                Arguments.of("\"STANDARD\"", "\"GOLD\"",
                        "$.versions[0].plans.GOLD: unknown plan code"),
                Arguments.of("2025-01-01", "2025-02-30",
                        "$.versions[0].effectiveFrom must be an ISO date (yyyy-MM-dd): 2025-02-30"),
                Arguments.of("\"maxAge\": 49", "\"maxAge\": 49.5",
                        "$.versions[0].plans.STANDARD[0].maxAge must be a whole number: 49.5"),
                Arguments.of("\"3\": 1.040", "\"0\": 1.040",
                        "$.versions[0].termFactors.0: term must be a positive whole number of years"),
                Arguments.of("2.5", "0",
                        "$.versions[0].plans.STANDARD[0]: Rate for ages 30..49 must be positive"),
                Arguments.of("2.5", "\"2.5\"",
                        "$.versions[0].plans.STANDARD[0].ratePerThousand must be a number"));
    }

    @ParameterizedTest(name = "[{index}] {2}")
    @MethodSource("invalidDocuments")
    void rejectsInvalidDocuments(String find, String replace, String expectedMessage) {
        String json = VALID.replace(find, replace);
        assertNotEquals(VALID, json);
        RateTableFormatException e = assertThrows(RateTableFormatException.class, () -> RateTableReader.parse(json));
        assertEquals(expectedMessage, e.getMessage());
    }

    @Test
    void rejectsWrongStructure() {
        assertEquals("$.versions must be an array", assertThrows(RateTableFormatException.class,
                () -> RateTableReader.parse("{\"currency\":\"CAD\",\"versions\":{}}")).getMessage());
        assertEquals("$ must be an object", assertThrows(RateTableFormatException.class,
                () -> RateTableReader.parse("[]")).getMessage());
        assertEquals("$.versions[0] must be an object", assertThrows(RateTableFormatException.class,
                () -> RateTableReader.parse("{\"currency\":\"CAD\",\"versions\":[1]}")).getMessage());
    }

    @Test
    void rejectsDuplicateVersions() {
        String twoVersions = VALID.replace("\"versions\": [", "\"versions\": [ "
                + "{ \"effectiveFrom\": \"2025-01-01\", \"termFactors\": { \"1\": 1 },"
                + " \"plans\": { \"SENIOR\": [ { \"minAge\": 50, \"maxAge\": 85, \"ratePerThousand\": 9 } ] } },");
        RateTableFormatException e = assertThrows(RateTableFormatException.class,
                () -> RateTableReader.parse(twoVersions));
        assertEquals("$.versions: Duplicate rate table effective 2025-01-01", e.getMessage());
    }

    @Test
    void rejectsEmptyVersions() {
        assertThrows(RateTableFormatException.class,
                () -> RateTableReader.parse("{\"currency\":\"CAD\",\"versions\":[]}"));
    }
}
