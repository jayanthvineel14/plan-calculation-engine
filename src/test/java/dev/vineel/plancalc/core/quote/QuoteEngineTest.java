package dev.vineel.plancalc.core.quote;

import dev.vineel.plancalc.core.CoreFixtures;
import dev.vineel.plancalc.core.billing.BillingFrequency;
import dev.vineel.plancalc.core.billing.BillingStrategies;
import dev.vineel.plancalc.core.eligibility.EligibilityEvaluator;
import dev.vineel.plancalc.core.plan.PlanCatalog;
import dev.vineel.plancalc.core.plan.PlanCode;
import dev.vineel.plancalc.core.proration.PolicyPeriod;
import dev.vineel.plancalc.core.rating.AgeBand;
import dev.vineel.plancalc.core.rating.RateTable;
import dev.vineel.plancalc.core.rating.RateTableSet;
import dev.vineel.plancalc.core.rating.RateUnavailableException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static dev.vineel.plancalc.core.CoreFixtures.codes;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuoteEngineTest {

    private static final RateTableSet RATES = CoreFixtures.productionRates();
    private static final LocalDate DOB = LocalDate.of(1985, 4, 12);
    private static final LocalDate EFFECTIVE = LocalDate.of(2026, 2, 1);

    @Test
    void quotesAnEligibleRequest() {
        QuoteResult result = engineOn(LocalDate.of(2026, 1, 10)).quote(request("250000", 1, BillingFrequency.MONTHLY));

        assertTrue(result.eligible());
        assertEquals(40, result.ageOnEffectiveDate());
        assertEquals("", codes(result.eligibility().findings()));
        PremiumQuote pricing = result.pricing().orElseThrow();
        assertEquals("CAD", pricing.currency());
        assertEquals(LocalDate.of(2025, 7, 1), pricing.premium().rateTableEffectiveFrom());
        assertEquals(new BigDecimal("552.62"), pricing.premium().annualPremium());
        assertEquals(12, pricing.schedule().count());
        assertEquals(new BigDecimal("552.62"), pricing.schedule().total());
        assertEquals(LocalDate.of(2027, 1, 1), pricing.schedule().installments().get(11).dueDate());
    }

    @Test
    void ineligibleRequestReturnsEveryFailureAndNoPricing() {
        QuoteRequest request = new QuoteRequest(LocalDate.of(1953, 3, 3), new BigDecimal("2000000"),
                PlanCode.STANDARD, 5, LocalDate.of(2026, 4, 30), BillingFrequency.ANNUAL);

        QuoteResult result = engineOn(LocalDate.of(2026, 5, 1)).quote(request);

        assertFalse(result.eligible());
        assertEquals(73, result.ageOnEffectiveDate());
        assertEquals("AGE_ABOVE_MAXIMUM|COVERAGE_ABOVE_MAXIMUM|TERM_AGE_LIMIT|EFFECTIVE_DATE_IN_PAST",
                codes(result.eligibility().failures()));
        assertNull(result.premiumQuote());
        assertTrue(result.pricing().isEmpty());
    }

    @Test
    void flaggedRequestIsStillPriced() {
        QuoteResult result = engineOn(LocalDate.of(2026, 1, 10)).quote(request("600000", 3, BillingFrequency.ANNUAL));

        assertTrue(result.eligible());
        assertEquals("HEALTH_QUESTIONNAIRE_REQUIRED", codes(result.eligibility().flags()));
        // 600000 x 2.2105 x 1.04 / 1000 = 1379.352
        assertEquals(new BigDecimal("1379.35"), result.pricing().orElseThrow().premium().annualPremium());
    }

    @Test
    void quoteDateComesFromTheClock() {
        QuoteRequest request = request("250000", 1, BillingFrequency.WEEKLY);
        assertTrue(engineOn(LocalDate.of(2025, 12, 3)).quote(request).eligible());
        assertEquals("EFFECTIVE_DATE_TOO_FAR_AHEAD",
                codes(engineOn(LocalDate.of(2025, 12, 2)).quote(request).eligibility().failures()));
        assertEquals("EFFECTIVE_DATE_IN_PAST",
                codes(engineOn(LocalDate.of(2026, 2, 2)).quote(request).eligibility().failures()));
    }

    @Test
    void failsWhenNoRateTableIsInForce() {
        QuoteRequest request = new QuoteRequest(DOB, new BigDecimal("250000"), PlanCode.STANDARD, 1,
                LocalDate.of(2023, 12, 15), BillingFrequency.ANNUAL);
        assertThrows(RateUnavailableException.class, () -> engineOn(LocalDate.of(2023, 12, 1)).quote(request));
    }

    @Test
    void refusesRateTablesThatDoNotCoverTheCatalog() {
        RateTableSet partial = new RateTableSet("CAD", List.of(new RateTable(LocalDate.of(2024, 1, 1),
                Map.of(1, BigDecimal.ONE, 3, BigDecimal.ONE, 5, BigDecimal.ONE),
                Map.of(PlanCode.STANDARD, List.of(new AgeBand(18, 60, BigDecimal.ONE)),
                        PlanCode.SENIOR, List.of(new AgeBand(50, 85, BigDecimal.ONE))))));
        assertThrows(IllegalStateException.class, () -> new QuoteEngine(PlanCatalog.defaultCatalog(), partial,
                BillingStrategies.defaults(), EligibilityEvaluator.forNewBusiness(),
                EligibilityEvaluator.forCoverageChange(), CoreFixtures.clockOn(LocalDate.of(2026, 1, 1))));
    }

    @Test
    void pricesACoverageChange() {
        CoverageChangeResult result = engineOn(LocalDate.of(2026, 8, 1)).quoteCoverageChange(
                change(PlanCode.STANDARD, 1, EFFECTIVE, "250000", "300000", LocalDate.of(2026, 8, 1)));

        assertTrue(result.eligible());
        CoverageChangeQuote pricing = result.pricing().orElseThrow();
        assertEquals(new BigDecimal("552.62"), pricing.currentAnnualPremium());
        assertEquals(new BigDecimal("663.15"), pricing.newAnnualPremium());
        assertEquals(new PolicyPeriod(EFFECTIVE, LocalDate.of(2027, 2, 1)), pricing.proration().period());
        assertEquals(184, pricing.proration().daysRemaining());
        assertEquals(new BigDecimal("55.72"), pricing.proration().adjustment());
    }

    @Test
    void coverageChangeKeepsTheRatesOfThePolicyStart() {
        CoverageChangeResult result = engineOn(LocalDate.of(2026, 3, 1)).quoteCoverageChange(new CoverageChangeRequest(
                LocalDate.of(1975, 7, 7), PlanCode.STANDARD, 3, LocalDate.of(2025, 6, 30),
                new BigDecimal("300000"), new BigDecimal("350000"), LocalDate.of(2026, 3, 1)));

        CoverageChangeQuote pricing = result.pricing().orElseThrow();
        assertEquals(49, result.ageOnEffectiveDate());
        assertEquals(LocalDate.of(2024, 1, 1), pricing.rateTableEffectiveFrom());
        assertEquals(new BigDecimal("36.79"), pricing.proration().adjustment());
    }

    @Test
    void ineligibleCoverageChangeIsNotPriced() {
        CoverageChangeResult result = engineOn(LocalDate.of(2026, 8, 1)).quoteCoverageChange(
                change(PlanCode.STANDARD, 1, EFFECTIVE, "250000", "1200000", LocalDate.of(2026, 8, 1)));

        assertFalse(result.eligible());
        assertEquals("COVERAGE_ABOVE_MAXIMUM", codes(result.eligibility().failures()));
        assertTrue(result.pricing().isEmpty());
    }

    @Test
    void rejectsChangeDatesOutsideTheTerm() {
        QuoteEngine engine = engineOn(LocalDate.of(2026, 8, 1));
        assertThrows(InvalidCoverageChangeException.class, () -> engine.quoteCoverageChange(
                change(PlanCode.STANDARD, 1, EFFECTIVE, "250000", "300000", LocalDate.of(2026, 1, 31))));
        InvalidCoverageChangeException e = assertThrows(InvalidCoverageChangeException.class,
                () -> engine.quoteCoverageChange(
                        change(PlanCode.STANDARD, 1, EFFECTIVE, "250000", "300000", LocalDate.of(2027, 2, 1))));
        assertEquals("Change date 2027-02-01 must be on or after the policy effective date 2026-02-01"
                + " and before the end of the term on 2027-02-01.", e.getMessage());
        assertTrue(engine.quoteCoverageChange(
                change(PlanCode.STANDARD, 3, EFFECTIVE, "250000", "300000", LocalDate.of(2027, 2, 1))).eligible());
    }

    @Test
    void requestsValidateTheirInputs() {
        assertThrows(IllegalArgumentException.class, () -> new QuoteRequest(DOB, new BigDecimal("1.001"),
                PlanCode.STANDARD, 1, EFFECTIVE, BillingFrequency.ANNUAL));
        assertThrows(IllegalArgumentException.class, () -> new QuoteRequest(DOB, new BigDecimal("-1"),
                PlanCode.STANDARD, 1, EFFECTIVE, BillingFrequency.ANNUAL));
        assertThrows(IllegalArgumentException.class, () -> new QuoteRequest(DOB, BigDecimal.TEN,
                PlanCode.STANDARD, 0, EFFECTIVE, BillingFrequency.ANNUAL));
        assertThrows(NullPointerException.class, () -> new QuoteRequest(DOB, BigDecimal.TEN,
                null, 1, EFFECTIVE, BillingFrequency.ANNUAL));
    }

    private static QuoteEngine engineOn(LocalDate today) {
        return QuoteEngine.withDefaults(RATES, CoreFixtures.clockOn(today));
    }

    private static QuoteRequest request(String coverage, int term, BillingFrequency frequency) {
        return new QuoteRequest(DOB, new BigDecimal(coverage), PlanCode.STANDARD, term, EFFECTIVE, frequency);
    }

    private static CoverageChangeRequest change(PlanCode plan, int term, LocalDate effective, String current,
            String proposed, LocalDate changeDate) {
        return new CoverageChangeRequest(DOB, plan, term, effective, new BigDecimal(current),
                new BigDecimal(proposed), changeDate);
    }
}
