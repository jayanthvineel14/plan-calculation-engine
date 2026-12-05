package dev.vineel.plancalc.web.dto;

import dev.vineel.plancalc.core.quote.QuoteResult;

/**
 * Response of {@code POST /api/v1/quotes}.
 *
 * @param eligibility eligibility outcome, always present
 * @param premium     pricing, omitted when the request is not eligible
 */
public record QuoteResponse(EligibilityView eligibility, PremiumView premium) {

    public static QuoteResponse from(QuoteResult result) {
        return new QuoteResponse(
                EligibilityView.from(result.ageOnEffectiveDate(), result.eligibility()),
                result.pricing().map(PremiumView::from).orElse(null));
    }
}
