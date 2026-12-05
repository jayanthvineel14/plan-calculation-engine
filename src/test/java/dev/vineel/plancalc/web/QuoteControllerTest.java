package dev.vineel.plancalc.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Full application context with MockMvc; "today" is pinned to 2026-01-10 in the business time zone. */
@SpringBootTest
@AutoConfigureMockMvc
class QuoteControllerTest {

    @TestConfiguration
    static class FixedClockConfiguration {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-01-10T17:00:00Z"), ZoneId.of("America/Toronto"));
        }
    }

    @Autowired
    private MockMvc mvc;

    @Test
    void quotesAnEligibleRequestWithItsInstallmentSchedule() throws Exception {
        String body = postJson("/api/v1/quotes", """
                {
                  "dateOfBirth": "1985-04-12",
                  "coverageAmount": 250000,
                  "planCode": "STANDARD",
                  "termYears": 1,
                  "effectiveDate": "2026-02-01",
                  "billingFrequency": "MONTHLY"
                }
                """)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.eligibility.eligible").value(true))
                .andExpect(jsonPath("$.eligibility.ageOnEffectiveDate").value(40))
                .andExpect(jsonPath("$.eligibility.failures.length()").value(0))
                .andExpect(jsonPath("$.eligibility.flags.length()").value(0))
                .andExpect(jsonPath("$.premium.currency").value("CAD"))
                .andExpect(jsonPath("$.premium.rateTableEffectiveFrom").value("2025-07-01"))
                .andExpect(jsonPath("$.premium.billingFrequency").value("MONTHLY"))
                .andExpect(jsonPath("$.premium.installmentCount").value(12))
                .andExpect(jsonPath("$.premium.installments.length()").value(12))
                .andExpect(jsonPath("$.premium.installments[0].sequence").value(1))
                .andExpect(jsonPath("$.premium.installments[0].dueDate").value("2026-02-01"))
                .andExpect(jsonPath("$.premium.installments[11].dueDate").value("2027-01-01"))
                .andReturn().getResponse().getContentAsString();

        // Money is checked on the raw JSON so the scale (two decimals) is verified too.
        assertContains(body, "\"ratePerThousand\":2.2105");
        assertContains(body, "\"termFactor\":1.00");
        assertContains(body, "\"annualPremium\":552.62");
        assertContains(body, "{\"sequence\":1,\"dueDate\":\"2026-02-01\",\"amount\":46.05}");
        assertContains(body, "{\"sequence\":12,\"dueDate\":\"2027-01-01\",\"amount\":46.07}");
    }

    @Test
    void returnsEveryReasonCodeForAnIneligibleRequest() throws Exception {
        postJson("/api/v1/quotes", """
                {
                  "dateOfBirth": "1953-03-03",
                  "coverageAmount": 2000000,
                  "planCode": "STANDARD",
                  "termYears": 5,
                  "effectiveDate": "2026-01-09",
                  "billingFrequency": "ANNUAL"
                }
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligibility.eligible").value(false))
                .andExpect(jsonPath("$.eligibility.ageOnEffectiveDate").value(72))
                .andExpect(jsonPath("$.eligibility.failures.length()").value(4))
                .andExpect(jsonPath("$.eligibility.failures[0].code").value("AGE_ABOVE_MAXIMUM"))
                .andExpect(jsonPath("$.eligibility.failures[1].code").value("COVERAGE_ABOVE_MAXIMUM"))
                .andExpect(jsonPath("$.eligibility.failures[2].code").value("TERM_AGE_LIMIT"))
                .andExpect(jsonPath("$.eligibility.failures[3].code").value("EFFECTIVE_DATE_IN_PAST"))
                .andExpect(jsonPath("$.eligibility.failures[3].message")
                        .value("Effective date 2026-01-09 is before the quote date 2026-01-10."))
                .andExpect(jsonPath("$.premium").doesNotExist());
    }

    @Test
    void flagsCoverageThatNeedsAHealthQuestionnaire() throws Exception {
        String body = postJson("/api/v1/quotes", """
                {
                  "dateOfBirth": "1985-04-12",
                  "coverageAmount": 600000.00,
                  "planCode": "STANDARD",
                  "termYears": 3,
                  "effectiveDate": "2026-03-01",
                  "billingFrequency": "WEEKLY"
                }
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligibility.eligible").value(true))
                .andExpect(jsonPath("$.eligibility.flags[0].code").value("HEALTH_QUESTIONNAIRE_REQUIRED"))
                .andExpect(jsonPath("$.premium.installmentCount").value(52))
                .andReturn().getResponse().getContentAsString();

        // 600000 x 2.2105 x 1.04 / 1000 = 1379.352
        assertContains(body, "\"annualPremium\":1379.35");
    }

    @Test
    void reportsInvalidFieldsAsProblemDetail() throws Exception {
        postJson("/api/v1/quotes", """
                {
                  "dateOfBirth": "2099-01-01",
                  "coverageAmount": -5,
                  "termYears": 7,
                  "effectiveDate": "2026-02-01",
                  "billingFrequency": "MONTHLY"
                }
                """)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:plancalc:problem:invalid-request"))
                .andExpect(jsonPath("$.title").value("Invalid request"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("The request has 4 invalid field(s)."))
                .andExpect(jsonPath("$.errors.length()").value(4))
                .andExpect(jsonPath("$.errors[0].field").value("coverageAmount"))
                .andExpect(jsonPath("$.errors[0].message").value("must be greater than zero"))
                .andExpect(jsonPath("$.errors[1].field").value("dateOfBirth"))
                .andExpect(jsonPath("$.errors[1].message").value("must be in the past"))
                .andExpect(jsonPath("$.errors[2].field").value("planCode"))
                .andExpect(jsonPath("$.errors[2].message").value("is required"))
                .andExpect(jsonPath("$.errors[3].field").value("termYears"))
                .andExpect(jsonPath("$.errors[3].message").value("must be between 1 and 5"));
    }

    @Test
    void rejectsCoverageWithFractionsOfACent() throws Exception {
        postJson("/api/v1/quotes", """
                {
                  "dateOfBirth": "1985-04-12",
                  "coverageAmount": 250000.005,
                  "planCode": "STANDARD",
                  "termYears": 1,
                  "effectiveDate": "2026-02-01",
                  "billingFrequency": "MONTHLY"
                }
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("coverageAmount"))
                .andExpect(jsonPath("$.errors[0].message").value("must have at most 9 digits and 2 decimal places"));
    }

    @Test
    void explainsUnknownEnumValues() throws Exception {
        postJson("/api/v1/quotes", """
                {
                  "dateOfBirth": "1985-04-12",
                  "coverageAmount": 250000,
                  "planCode": "STANDARD",
                  "termYears": 1,
                  "effectiveDate": "2026-02-01",
                  "billingFrequency": "DAILY"
                }
                """)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:plancalc:problem:malformed-request"))
                .andExpect(jsonPath("$.title").value("Malformed request body"))
                .andExpect(jsonPath("$.detail").value(
                        "Field 'billingFrequency' has an invalid value. Allowed values: ANNUAL, MONTHLY, BI_WEEKLY, WEEKLY."));
    }

    @Test
    void explainsInvalidDates() throws Exception {
        postJson("/api/v1/quotes", """
                {
                  "dateOfBirth": "1985-04-12",
                  "coverageAmount": 250000,
                  "planCode": "STANDARD",
                  "termYears": 1,
                  "effectiveDate": "01/02/2026",
                  "billingFrequency": "MONTHLY"
                }
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Field 'effectiveDate' must be a date in the format yyyy-MM-dd."));
    }

    @Test
    void doesNotTruncateFractionalTerms() throws Exception {
        postJson("/api/v1/quotes", """
                {
                  "dateOfBirth": "1985-04-12",
                  "coverageAmount": 250000,
                  "planCode": "STANDARD",
                  "termYears": 1.5,
                  "effectiveDate": "2026-02-01",
                  "billingFrequency": "MONTHLY"
                }
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Field 'termYears' has an invalid value."));
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/api/v1/quotes", "{\"dateOfBirth\": ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("The request body is not valid JSON."));
    }

    @Test
    void pricesACoverageChange() throws Exception {
        String body = postJson("/api/v1/quotes/coverage-change", """
                {
                  "dateOfBirth": "1985-04-12",
                  "planCode": "STANDARD",
                  "termYears": 1,
                  "policyEffectiveDate": "2026-02-01",
                  "currentCoverageAmount": 250000,
                  "newCoverageAmount": 300000,
                  "changeDate": "2026-08-01"
                }
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligibility.eligible").value(true))
                .andExpect(jsonPath("$.adjustment.periodStart").value("2026-02-01"))
                .andExpect(jsonPath("$.adjustment.periodEnd").value("2027-02-01"))
                .andExpect(jsonPath("$.adjustment.daysInPeriod").value(365))
                .andExpect(jsonPath("$.adjustment.daysRemaining").value(184))
                .andReturn().getResponse().getContentAsString();

        assertContains(body, "\"currentAnnualPremium\":552.62");
        assertContains(body, "\"newAnnualPremium\":663.15");
        assertContains(body, "\"proratedAdjustment\":55.72");
    }

    @Test
    void rejectsACoverageChangeOutsideTheTerm() throws Exception {
        postJson("/api/v1/quotes/coverage-change", """
                {
                  "dateOfBirth": "1985-04-12",
                  "planCode": "STANDARD",
                  "termYears": 1,
                  "policyEffectiveDate": "2026-02-01",
                  "currentCoverageAmount": 250000,
                  "newCoverageAmount": 300000,
                  "changeDate": "2027-02-01"
                }
                """)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:plancalc:problem:invalid-coverage-change"))
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.detail").value("Change date 2027-02-01 must be on or after the policy effective "
                        + "date 2026-02-01 and before the end of the term on 2027-02-01."));
    }

    @Test
    void reportsMissingRatesAsUnprocessable() throws Exception {
        postJson("/api/v1/quotes/coverage-change", """
                {
                  "dateOfBirth": "1985-04-12",
                  "planCode": "STANDARD",
                  "termYears": 5,
                  "policyEffectiveDate": "2023-06-01",
                  "currentCoverageAmount": 250000,
                  "newCoverageAmount": 300000,
                  "changeDate": "2026-01-05"
                }
                """)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.type").value("urn:plancalc:problem:rate-unavailable"))
                .andExpect(jsonPath("$.detail").value(
                        "No rate table is in force on 2023-06-01; the earliest table starts on 2024-01-01."));
    }

    @Test
    void keepsFrameworkErrorsInProblemDetailFormat() throws Exception {
        mvc.perform(get("/api/v1/quotes"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(405));

        mvc.perform(post("/api/v1/quotes").contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415));
    }

    @Test
    void exposesHealth() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    private ResultActions postJson(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static void assertContains(String body, String expected) {
        assertTrue(body.contains(expected), () -> "expected " + expected + " in " + body);
    }
}
