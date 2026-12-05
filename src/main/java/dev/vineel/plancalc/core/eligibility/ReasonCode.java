package dev.vineel.plancalc.core.eligibility;

/** Machine-readable codes for eligibility findings. The names are part of the public API. */
public enum ReasonCode {
    AGE_BELOW_MINIMUM(Severity.FAILURE),
    AGE_ABOVE_MAXIMUM(Severity.FAILURE),
    COVERAGE_BELOW_MINIMUM(Severity.FAILURE),
    COVERAGE_ABOVE_MAXIMUM(Severity.FAILURE),
    HEALTH_QUESTIONNAIRE_REQUIRED(Severity.FLAG),
    TERM_NOT_OFFERED(Severity.FAILURE),
    TERM_AGE_LIMIT(Severity.FAILURE),
    EFFECTIVE_DATE_IN_PAST(Severity.FAILURE),
    EFFECTIVE_DATE_TOO_FAR_AHEAD(Severity.FAILURE);

    private final Severity severity;

    ReasonCode(Severity severity) {
        this.severity = severity;
    }

    public Severity severity() {
        return severity;
    }
}
