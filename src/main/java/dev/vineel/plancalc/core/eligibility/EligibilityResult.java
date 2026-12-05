package dev.vineel.plancalc.core.eligibility;

import java.util.List;
import java.util.Objects;

/**
 * All findings of an evaluation, in rule order.
 *
 * <p>The request is eligible when no finding has {@link Severity#FAILURE} severity; flags do not block a quote.
 */
public record EligibilityResult(List<EligibilityFinding> findings) {

    public EligibilityResult {
        findings = List.copyOf(Objects.requireNonNull(findings, "findings"));
    }

    public boolean eligible() {
        return failures().isEmpty();
    }

    public List<EligibilityFinding> failures() {
        return withSeverity(Severity.FAILURE);
    }

    public List<EligibilityFinding> flags() {
        return withSeverity(Severity.FLAG);
    }

    private List<EligibilityFinding> withSeverity(Severity severity) {
        return findings.stream().filter(f -> f.severity() == severity).toList();
    }
}
