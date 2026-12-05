package dev.vineel.plancalc.web.dto;

import dev.vineel.plancalc.core.quote.CoverageChangeResult;

/**
 * Response of {@code POST /api/v1/quotes/coverage-change}.
 *
 * @param eligibility eligibility of the new coverage, always present
 * @param adjustment  pricing, omitted when the change is not eligible
 */
public record CoverageChangeResponse(EligibilityView eligibility, AdjustmentView adjustment) {

    public static CoverageChangeResponse from(CoverageChangeResult result) {
        return new CoverageChangeResponse(
                EligibilityView.from(result.ageOnEffectiveDate(), result.eligibility()),
                result.pricing().map(AdjustmentView::from).orElse(null));
    }
}
