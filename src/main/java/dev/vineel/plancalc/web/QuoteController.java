package dev.vineel.plancalc.web;

import dev.vineel.plancalc.core.quote.QuoteEngine;
import dev.vineel.plancalc.web.dto.CoverageChangeRequestBody;
import dev.vineel.plancalc.web.dto.CoverageChangeResponse;
import dev.vineel.plancalc.web.dto.QuoteRequestBody;
import dev.vineel.plancalc.web.dto.QuoteResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP adapter for the quote engine. It only validates and maps; all business decisions are made in the core.
 *
 * <p>An ineligible request is a normal business outcome and is returned with status 200 and
 * {@code eligibility.eligible = false}. Malformed requests get 400 and requests the engine cannot price get 422,
 * both as RFC 7807 problem details.
 */
@RestController
@RequestMapping("/api/v1/quotes")
public class QuoteController {

    private final QuoteEngine engine;

    public QuoteController(QuoteEngine engine) {
        this.engine = engine;
    }

    @PostMapping
    public QuoteResponse quote(@Valid @RequestBody QuoteRequestBody body) {
        return QuoteResponse.from(engine.quote(body.toDomain()));
    }

    @PostMapping("/coverage-change")
    public CoverageChangeResponse coverageChange(@Valid @RequestBody CoverageChangeRequestBody body) {
        return CoverageChangeResponse.from(engine.quoteCoverageChange(body.toDomain()));
    }
}
