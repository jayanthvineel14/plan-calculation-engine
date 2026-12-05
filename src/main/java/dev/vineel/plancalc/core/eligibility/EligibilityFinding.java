package dev.vineel.plancalc.core.eligibility;

import java.util.Objects;

/**
 * One outcome of an eligibility rule.
 *
 * @param code    machine-readable reason
 * @param message human-readable explanation
 */
public record EligibilityFinding(ReasonCode code, String message) {

    public EligibilityFinding {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(message, "message");
    }

    public Severity severity() {
        return code.severity();
    }
}
