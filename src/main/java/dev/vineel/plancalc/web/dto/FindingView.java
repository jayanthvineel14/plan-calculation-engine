package dev.vineel.plancalc.web.dto;

import dev.vineel.plancalc.core.eligibility.EligibilityFinding;
import dev.vineel.plancalc.core.eligibility.ReasonCode;

/**
 * Eligibility finding as returned by the API.
 *
 * @param code    machine-readable reason code
 * @param message human-readable explanation
 */
public record FindingView(ReasonCode code, String message) {

    static FindingView from(EligibilityFinding finding) {
        return new FindingView(finding.code(), finding.message());
    }
}
