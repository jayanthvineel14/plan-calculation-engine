package dev.vineel.plancalc.core;

import dev.vineel.plancalc.core.eligibility.EligibilityContext;
import dev.vineel.plancalc.core.eligibility.EligibilityFinding;
import dev.vineel.plancalc.core.plan.PlanCatalog;
import dev.vineel.plancalc.core.plan.PlanCode;
import dev.vineel.plancalc.core.rating.RateTableReader;
import dev.vineel.plancalc.core.rating.RateTableSet;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Collectors;

/** Shared test data for the core tests. */
public final class CoreFixtures {

    public static final PlanCatalog CATALOG = PlanCatalog.defaultCatalog();

    /** Effective date and quote date used when a test does not care about the date window. */
    public static final LocalDate EFFECTIVE = LocalDate.of(2026, 3, 1);
    public static final LocalDate AS_OF = LocalDate.of(2026, 2, 15);

    private CoreFixtures() {
    }

    /** The rate tables shipped with the service ({@code src/main/resources/rates/rate-tables.json}). */
    public static RateTableSet productionRates() {
        try (InputStream in = CoreFixtures.class.getResourceAsStream("/rates/rate-tables.json")) {
            if (in == null) {
                throw new IllegalStateException("rates/rate-tables.json is not on the classpath");
            }
            return RateTableReader.read(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static Clock clockOn(LocalDate today) {
        return Clock.fixed(today.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);
    }

    public static EligibilityContext context(PlanCode plan, int age, String coverage, int termYears) {
        return context(plan, age, coverage, termYears, EFFECTIVE, AS_OF);
    }

    public static EligibilityContext context(PlanCode plan, int age, String coverage, int termYears,
            LocalDate effectiveDate, LocalDate asOfDate) {
        return new EligibilityContext(CATALOG.get(plan), age, new BigDecimal(coverage), termYears,
                effectiveDate, asOfDate);
    }

    /** Reason codes joined with '|', in order; empty string when there are none. */
    public static String codes(List<EligibilityFinding> findings) {
        return findings.stream().map(f -> f.code().name()).collect(Collectors.joining("|"));
    }
}
