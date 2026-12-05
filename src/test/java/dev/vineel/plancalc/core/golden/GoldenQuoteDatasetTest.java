package dev.vineel.plancalc.core.golden;

import dev.vineel.plancalc.core.CoreFixtures;
import dev.vineel.plancalc.core.billing.BillingFrequency;
import dev.vineel.plancalc.core.billing.Installment;
import dev.vineel.plancalc.core.eligibility.ReasonCode;
import dev.vineel.plancalc.core.plan.PlanCode;
import dev.vineel.plancalc.core.quote.PremiumQuote;
import dev.vineel.plancalc.core.quote.QuoteEngine;
import dev.vineel.plancalc.core.quote.QuoteRequest;
import dev.vineel.plancalc.core.quote.QuoteResult;
import dev.vineel.plancalc.core.rating.RateTableSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.aggregator.ArgumentsAccessor;
import org.junit.jupiter.params.provider.CsvFileSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static dev.vineel.plancalc.core.CoreFixtures.codes;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Replays {@code golden/quotes.csv} through the engine and checks every expected value exactly. The same file is
 * checked by the independent C++ oracle in {@code tools/oracle}.
 */
class GoldenQuoteDatasetTest {

    private static final String RESOURCE = "/golden/quotes.csv";
    private static final RateTableSet RATES = CoreFixtures.productionRates();

    private static final int CASE_ID = 0;
    private static final int QUOTE_DATE = 2;
    private static final int DATE_OF_BIRTH = 3;
    private static final int COVERAGE = 4;
    private static final int PLAN = 5;
    private static final int TERM = 6;
    private static final int EFFECTIVE_DATE = 7;
    private static final int FREQUENCY = 8;
    private static final int ELIGIBLE = 9;
    private static final int FAILURES = 10;
    private static final int FLAGS = 11;
    private static final int AGE = 12;
    private static final int RATE_VERSION = 13;
    private static final int RATE = 14;
    private static final int TERM_FACTOR = 15;
    private static final int ANNUAL_PREMIUM = 16;
    private static final int INSTALLMENT_COUNT = 17;
    private static final int INSTALLMENT_AMOUNT = 18;
    private static final int LAST_AMOUNT = 19;
    private static final int FIRST_DUE = 20;
    private static final int SECOND_DUE = 21;
    private static final int LAST_DUE = 22;
    private static final int COLUMNS = 23;

    @ParameterizedTest(name = "{0} {1}")
    @CsvFileSource(resources = RESOURCE, numLinesToSkip = 1)
    void engineMatchesGoldenRow(ArgumentsAccessor row) {
        assertEquals(COLUMNS, row.size(), "column count");
        String id = row.getString(CASE_ID);
        QuoteEngine engine = QuoteEngine.withDefaults(RATES, CoreFixtures.clockOn(date(row, QUOTE_DATE)));
        QuoteRequest request = new QuoteRequest(
                date(row, DATE_OF_BIRTH),
                new BigDecimal(row.getString(COVERAGE)),
                PlanCode.valueOf(row.getString(PLAN)),
                Integer.parseInt(row.getString(TERM)),
                date(row, EFFECTIVE_DATE),
                BillingFrequency.valueOf(row.getString(FREQUENCY)));

        QuoteResult result = engine.quote(request);

        assertEquals(Boolean.parseBoolean(row.getString(ELIGIBLE)), result.eligible(), id + " eligible");
        assertEquals(text(row, FAILURES), codes(result.eligibility().failures()), id + " failures");
        assertEquals(text(row, FLAGS), codes(result.eligibility().flags()), id + " flags");
        assertEquals(Integer.parseInt(row.getString(AGE)), result.ageOnEffectiveDate(), id + " age");
        if (!result.eligible()) {
            assertNull(result.premiumQuote(), id + " ineligible rows have no pricing");
            assertNull(row.getString(ANNUAL_PREMIUM), id + " ineligible rows have no expected premium");
            return;
        }

        PremiumQuote pricing = result.premiumQuote();
        assertEquals(date(row, RATE_VERSION), pricing.premium().rateTableEffectiveFrom(), id + " rate version");
        assertEquals(decimal(row, RATE), pricing.premium().ratePerThousand(), id + " rate");
        assertEquals(decimal(row, TERM_FACTOR), pricing.premium().termFactor(), id + " term factor");
        assertEquals(decimal(row, ANNUAL_PREMIUM), pricing.premium().annualPremium(), id + " annual premium");

        List<Installment> installments = pricing.schedule().installments();
        int count = Integer.parseInt(row.getString(INSTALLMENT_COUNT));
        assertEquals(count, installments.size(), id + " installment count");
        for (int i = 0; i < count - 1; i++) {
            assertEquals(decimal(row, INSTALLMENT_AMOUNT), installments.get(i).amount(), id + " installment " + (i + 1));
        }
        assertEquals(decimal(row, LAST_AMOUNT), installments.get(count - 1).amount(), id + " last installment");
        assertEquals(pricing.premium().annualPremium(), pricing.schedule().total(), id + " schedule total");

        assertEquals(date(row, FIRST_DUE), installments.get(0).dueDate(), id + " first due");
        if (count > 1) {
            assertEquals(date(row, SECOND_DUE), installments.get(1).dueDate(), id + " second due");
        } else {
            assertNull(row.getString(SECOND_DUE), id + " single installment has no second due date");
        }
        assertEquals(date(row, LAST_DUE), installments.get(count - 1).dueDate(), id + " last due");
        for (int i = 1; i < count; i++) {
            assertTrue(installments.get(i).dueDate().isAfter(installments.get(i - 1).dueDate()), id + " due dates ascend");
        }
    }

    @Test
    void datasetCoversTheRequiredScenarios() {
        List<String[]> rows = GoldenCsv.read(RESOURCE);
        assertTrue(rows.size() >= 40, "at least 40 golden rows, found " + rows.size());

        Set<BillingFrequency> pricedFrequencies = EnumSet.noneOf(BillingFrequency.class);
        Set<ReasonCode> reasonCodes = EnumSet.noneOf(ReasonCode.class);
        boolean leapDayDue = false;
        for (String[] row : rows) {
            assertEquals(COLUMNS, row.length, "column count of " + row[CASE_ID]);
            if (row[ELIGIBLE].equals("true")) {
                pricedFrequencies.add(BillingFrequency.valueOf(row[FREQUENCY]));
            }
            for (String codes : List.of(row[FAILURES], row[FLAGS])) {
                if (!codes.isEmpty()) {
                    for (String code : codes.split("\\|")) {
                        reasonCodes.add(ReasonCode.valueOf(code));
                    }
                }
            }
            leapDayDue |= List.of(row[FIRST_DUE], row[SECOND_DUE], row[LAST_DUE]).stream().anyMatch(d -> d.endsWith("-02-29"));
        }
        assertEquals(EnumSet.allOf(BillingFrequency.class), pricedFrequencies, "every frequency is priced");
        assertEquals(EnumSet.allOf(ReasonCode.class), reasonCodes, "every reason code is exercised");
        assertTrue(leapDayDue, "at least one installment falls on 29 February");
    }

    private static LocalDate date(ArgumentsAccessor row, int column) {
        return LocalDate.parse(row.getString(column));
    }

    private static BigDecimal decimal(ArgumentsAccessor row, int column) {
        return new BigDecimal(row.getString(column));
    }

    private static String text(ArgumentsAccessor row, int column) {
        String value = row.getString(column);
        return value == null ? "" : value;
    }
}
