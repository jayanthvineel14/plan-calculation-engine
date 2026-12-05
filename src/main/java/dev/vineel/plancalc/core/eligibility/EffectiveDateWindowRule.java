package dev.vineel.plancalc.core.eligibility;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * The effective date may not be in the past and may be at most {@code maxDaysAhead} days after the date
 * of the request (60 by default). Both ends of the window are inclusive.
 */
public final class EffectiveDateWindowRule implements EligibilityRule {

    public static final int DEFAULT_MAX_DAYS_AHEAD = 60;

    private final int maxDaysAhead;

    public EffectiveDateWindowRule() {
        this(DEFAULT_MAX_DAYS_AHEAD);
    }

    public EffectiveDateWindowRule(int maxDaysAhead) {
        if (maxDaysAhead < 0) {
            throw new IllegalArgumentException("maxDaysAhead must not be negative");
        }
        this.maxDaysAhead = maxDaysAhead;
    }

    @Override
    public List<EligibilityFinding> evaluate(EligibilityContext context) {
        LocalDate effective = context.effectiveDate();
        LocalDate asOf = context.asOfDate();
        if (effective.isBefore(asOf)) {
            return List.of(new EligibilityFinding(ReasonCode.EFFECTIVE_DATE_IN_PAST,
                    "Effective date " + effective + " is before the quote date " + asOf + "."));
        }
        if (ChronoUnit.DAYS.between(asOf, effective) > maxDaysAhead) {
            return List.of(new EligibilityFinding(ReasonCode.EFFECTIVE_DATE_TOO_FAR_AHEAD,
                    "Effective date " + effective + " is more than " + maxDaysAhead
                            + " days after the quote date " + asOf + "."));
        }
        return List.of();
    }
}
