package dev.vineel.plancalc.web.dto;

import dev.vineel.plancalc.core.eligibility.EligibilityResult;

import java.util.List;

/**
 * Eligibility part of a response.
 *
 * @param eligible           true when no rule failed
 * @param ageOnEffectiveDate age in completed years on the (policy) effective date
 * @param failures           rules that block the request
 * @param flags              extra underwriting steps that do not block the request
 */
public record EligibilityView(
        boolean eligible,
        int ageOnEffectiveDate,
        List<FindingView> failures,
        List<FindingView> flags) {

    static EligibilityView from(int ageOnEffectiveDate, EligibilityResult result) {
        return new EligibilityView(result.eligible(), ageOnEffectiveDate,
                result.failures().stream().map(FindingView::from).toList(),
                result.flags().stream().map(FindingView::from).toList());
    }
}
