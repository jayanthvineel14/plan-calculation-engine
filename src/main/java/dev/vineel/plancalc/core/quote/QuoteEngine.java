package dev.vineel.plancalc.core.quote;

import dev.vineel.plancalc.core.billing.BillingStrategies;
import dev.vineel.plancalc.core.billing.InstallmentSchedule;
import dev.vineel.plancalc.core.eligibility.EligibilityContext;
import dev.vineel.plancalc.core.eligibility.EligibilityEvaluator;
import dev.vineel.plancalc.core.eligibility.EligibilityResult;
import dev.vineel.plancalc.core.plan.PlanCatalog;
import dev.vineel.plancalc.core.plan.PlanDefinition;
import dev.vineel.plancalc.core.proration.PolicyPeriod;
import dev.vineel.plancalc.core.proration.Proration;
import dev.vineel.plancalc.core.proration.ProrationCalculator;
import dev.vineel.plancalc.core.rating.PremiumCalculator;
import dev.vineel.plancalc.core.rating.RateTableSet;
import dev.vineel.plancalc.core.rating.RatedPremium;
import dev.vineel.plancalc.core.time.Ages;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Entry point of the calculation core: eligibility, rating, billing schedule and coverage-change proration.
 *
 * <p>Instances are immutable and thread-safe.
 */
public final class QuoteEngine {

    private final PlanCatalog plans;
    private final RateTableSet rates;
    private final PremiumCalculator premiums;
    private final BillingStrategies billing;
    private final EligibilityEvaluator newBusinessRules;
    private final EligibilityEvaluator coverageChangeRules;
    private final ProrationCalculator proration;
    private final Clock clock;

    /**
     * @throws IllegalStateException if the rate tables do not cover every plan, age and term in the catalog
     */
    public QuoteEngine(PlanCatalog plans, RateTableSet rates, BillingStrategies billing,
            EligibilityEvaluator newBusinessRules, EligibilityEvaluator coverageChangeRules, Clock clock) {
        this.plans = Objects.requireNonNull(plans, "plans");
        this.rates = Objects.requireNonNull(rates, "rates");
        this.billing = Objects.requireNonNull(billing, "billing");
        this.newBusinessRules = Objects.requireNonNull(newBusinessRules, "newBusinessRules");
        this.coverageChangeRules = Objects.requireNonNull(coverageChangeRules, "coverageChangeRules");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.premiums = new PremiumCalculator(rates);
        this.proration = new ProrationCalculator();
        rates.verifyCovers(plans);
    }

    /** Engine with the default plan catalog, billing strategies and rules. */
    public static QuoteEngine withDefaults(RateTableSet rates, Clock clock) {
        return new QuoteEngine(PlanCatalog.defaultCatalog(), rates, BillingStrategies.defaults(),
                EligibilityEvaluator.forNewBusiness(), EligibilityEvaluator.forCoverageChange(), clock);
    }

    /**
     * Quotes a new policy. Ineligible requests are a normal outcome and return every failed rule instead of
     * throwing.
     */
    public QuoteResult quote(QuoteRequest request) {
        Objects.requireNonNull(request, "request");
        PlanDefinition plan = plans.get(request.planCode());
        LocalDate today = LocalDate.now(clock);
        int age = Ages.ageOn(request.dateOfBirth(), request.effectiveDate());

        EligibilityResult eligibility = newBusinessRules.evaluate(new EligibilityContext(
                plan, age, request.coverageAmount(), request.termYears(), request.effectiveDate(), today));
        if (!eligibility.eligible()) {
            return new QuoteResult(age, eligibility, null);
        }

        RatedPremium premium = premiums.annualPremium(
                plan.code(), age, request.coverageAmount(), request.termYears(), request.effectiveDate());
        InstallmentSchedule schedule = billing.forFrequency(request.billingFrequency())
                .schedule(premium.annualPremium(), request.effectiveDate());
        return new QuoteResult(age, eligibility, new PremiumQuote(rates.currency(), premium, schedule));
    }

    /**
     * Prices a mid-term coverage change. Both premiums use the issue age and the rate table in force on the
     * policy effective date, because rates are guaranteed for the term.
     *
     * @throws InvalidCoverageChangeException if the change date is not within the policy term
     */
    public CoverageChangeResult quoteCoverageChange(CoverageChangeRequest request) {
        Objects.requireNonNull(request, "request");
        LocalDate policyStart = request.policyEffectiveDate();
        LocalDate termEnd = policyStart.plusYears(request.termYears());
        if (request.changeDate().isBefore(policyStart) || !request.changeDate().isBefore(termEnd)) {
            throw new InvalidCoverageChangeException("Change date " + request.changeDate()
                    + " must be on or after the policy effective date " + policyStart
                    + " and before the end of the term on " + termEnd + ".");
        }

        PlanDefinition plan = plans.get(request.planCode());
        int age = Ages.ageOn(request.dateOfBirth(), policyStart);
        EligibilityResult eligibility = coverageChangeRules.evaluate(new EligibilityContext(
                plan, age, request.newCoverageAmount(), request.termYears(), policyStart, request.changeDate()));
        if (!eligibility.eligible()) {
            return new CoverageChangeResult(age, eligibility, null);
        }

        RatedPremium current = premiums.annualPremium(
                plan.code(), age, request.currentCoverageAmount(), request.termYears(), policyStart);
        RatedPremium proposed = premiums.annualPremium(
                plan.code(), age, request.newCoverageAmount(), request.termYears(), policyStart);
        PolicyPeriod policyYear = PolicyPeriod.policyYearContaining(policyStart, request.changeDate());
        Proration prorated = proration.prorate(
                policyYear, request.changeDate(), current.annualPremium(), proposed.annualPremium());
        return new CoverageChangeResult(age, eligibility, new CoverageChangeQuote(rates.currency(),
                current.rateTableEffectiveFrom(), current.annualPremium(), proposed.annualPremium(), prorated));
    }
}
