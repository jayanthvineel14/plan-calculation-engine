package dev.vineel.plancalc.core.golden;

import dev.vineel.plancalc.core.CoreFixtures;
import dev.vineel.plancalc.core.plan.PlanCode;
import dev.vineel.plancalc.core.proration.Proration;
import dev.vineel.plancalc.core.quote.CoverageChangeQuote;
import dev.vineel.plancalc.core.quote.CoverageChangeRequest;
import dev.vineel.plancalc.core.quote.CoverageChangeResult;
import dev.vineel.plancalc.core.quote.QuoteEngine;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.aggregator.ArgumentsAccessor;
import org.junit.jupiter.params.provider.CsvFileSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static dev.vineel.plancalc.core.CoreFixtures.codes;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Replays {@code golden/prorations.csv}; also checked by the C++ oracle. */
class GoldenProrationDatasetTest {

    private static final String RESOURCE = "/golden/prorations.csv";

    private static final int CASE_ID = 0;
    private static final int DATE_OF_BIRTH = 2;
    private static final int PLAN = 3;
    private static final int TERM = 4;
    private static final int POLICY_EFFECTIVE = 5;
    private static final int CURRENT_COVERAGE = 6;
    private static final int NEW_COVERAGE = 7;
    private static final int CHANGE_DATE = 8;
    private static final int FLAGS = 9;
    private static final int AGE = 10;
    private static final int RATE_VERSION = 11;
    private static final int CURRENT_PREMIUM = 12;
    private static final int NEW_PREMIUM = 13;
    private static final int PERIOD_START = 14;
    private static final int PERIOD_END = 15;
    private static final int DAYS_IN_PERIOD = 16;
    private static final int DAYS_REMAINING = 17;
    private static final int ADJUSTMENT = 18;
    private static final int COLUMNS = 19;

    // Coverage changes are not subject to the effective-date window, so the clock does not affect the result.
    private final QuoteEngine engine = QuoteEngine.withDefaults(
            CoreFixtures.productionRates(), CoreFixtures.clockOn(LocalDate.of(2026, 1, 1)));

    @ParameterizedTest(name = "{0} {1}")
    @CsvFileSource(resources = RESOURCE, numLinesToSkip = 1)
    void engineMatchesGoldenRow(ArgumentsAccessor row) {
        assertEquals(COLUMNS, row.size(), "column count");
        String id = row.getString(CASE_ID);

        CoverageChangeResult result = engine.quoteCoverageChange(new CoverageChangeRequest(
                date(row, DATE_OF_BIRTH),
                PlanCode.valueOf(row.getString(PLAN)),
                Integer.parseInt(row.getString(TERM)),
                date(row, POLICY_EFFECTIVE),
                decimal(row, CURRENT_COVERAGE),
                decimal(row, NEW_COVERAGE),
                date(row, CHANGE_DATE)));

        assertTrue(result.eligible(), id + " golden coverage changes are eligible");
        String expectedFlags = row.getString(FLAGS) == null ? "" : row.getString(FLAGS);
        assertEquals(expectedFlags, codes(result.eligibility().flags()), id + " flags");
        assertEquals(Integer.parseInt(row.getString(AGE)), result.ageOnEffectiveDate(), id + " age");

        CoverageChangeQuote pricing = result.changeQuote();
        assertEquals(date(row, RATE_VERSION), pricing.rateTableEffectiveFrom(), id + " rate version");
        assertEquals(decimal(row, CURRENT_PREMIUM), pricing.currentAnnualPremium(), id + " current premium");
        assertEquals(decimal(row, NEW_PREMIUM), pricing.newAnnualPremium(), id + " new premium");

        Proration proration = pricing.proration();
        assertEquals(date(row, PERIOD_START), proration.period().start(), id + " period start");
        assertEquals(date(row, PERIOD_END), proration.period().end(), id + " period end");
        assertEquals(Long.parseLong(row.getString(DAYS_IN_PERIOD)), proration.daysInPeriod(), id + " days in period");
        assertEquals(Long.parseLong(row.getString(DAYS_REMAINING)), proration.daysRemaining(), id + " days remaining");
        assertEquals(decimal(row, ADJUSTMENT), proration.adjustment(), id + " adjustment");
    }

    @Test
    void datasetCoversLeapYearsAndCredits() {
        List<String[]> rows = GoldenCsv.read(RESOURCE);
        assertTrue(rows.size() >= 12, "at least 12 proration rows");
        assertTrue(rows.stream().anyMatch(r -> r[DAYS_IN_PERIOD].equals("366")), "a 366-day policy year");
        assertTrue(rows.stream().anyMatch(r -> r[DAYS_IN_PERIOD].equals("365")), "a 365-day policy year");
        assertTrue(rows.stream().anyMatch(r -> r[ADJUSTMENT].startsWith("-")), "a credit");
        assertTrue(rows.stream().anyMatch(r -> r[POLICY_EFFECTIVE].endsWith("-02-29")), "a leap-day policy start");
    }

    private static LocalDate date(ArgumentsAccessor row, int column) {
        return LocalDate.parse(row.getString(column));
    }

    private static BigDecimal decimal(ArgumentsAccessor row, int column) {
        return new BigDecimal(row.getString(column));
    }
}
