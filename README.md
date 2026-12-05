# Plan Calculation Engine

A Spring Boot service that quotes insurance plans. Given an applicant, a plan and a billing frequency, it
decides whether the applicant is eligible, prices the plan from effective-dated rate tables, and returns
an installment schedule that adds up to the annual premium to the cent. It also prices mid-term coverage
changes with a prorated adjustment.

I built this as a portfolio project based on the kind of plan calculation service I have designed in
insurance work. It contains no proprietary code, and all plans, limits, rates and sample data in this
repository are fictional.

Java 17, Spring Boot 3.3, Maven. A C++17 program in `tools/oracle` checks the golden dataset
independently of the Java code.

## The problem

Quoting looks simple until the edge cases arrive:

- Eligibility has several independent rules (issue age, coverage limits, plan terms, effective date
  window), and a caller needs every reason a request fails, not only the first.
- Rates change over time. A quote must use the rate table in force on its effective date, and a
  later change to the policy must keep using the rates the policy was issued with.
- Money has to be exact. Dividing an annual premium into 12, 26 or 52 installments produces fractions of
  a cent, and the schedule still has to add up to the annual premium.
- Dates are full of traps: monthly billing from 31 January, policies that start on 29 February,
  birthdays on 29 February, and policy years that contain a leap day.

The goal of the design is to make each of those rules small, explicit and tested against data whose
expected values were not produced by the code under test.

## Architecture

```
                 HTTP / JSON
                      |
   +------------------v-------------------+   Spring layer (thin)
   |  QuoteController                     |   - Bean Validation on request bodies
   |  ApiExceptionHandler                 |   - RFC 7807 problem details
   |  EngineConfiguration                 |   - Actuator health and probes
   +------------------+-------------------+
                      | plain Java records
   +------------------v------------------------------------------------------+
   |  QuoteEngine                        dev.vineel.plancalc.core (JDK only) |
   |                                                                         |
   |  EligibilityEvaluator --> AgeBandRule, CoverageLimitRule,               |
   |                           PlanTermRule, EffectiveDateWindowRule         |
   |                                                                         |
   |  PremiumCalculator ----> RateTableSet (effective-dated) <-- rates JSON  |
   |                                                                         |
   |  BillingStrategies ----> Annual | Monthly | BiWeekly | Weekly           |
   |                          InstallmentSplitter (remainder on last)        |
   |                                                                         |
   |  ProrationCalculator --> PolicyPeriod (actual days in the policy year)  |
   +-------------------------------------------------------------------------+

   src/test/resources/golden/*.csv --+--> JUnit golden tests (Java, BigDecimal)
                                     +--> tools/oracle (C++17, integer cents)
```

Everything under `dev.vineel.plancalc.core` uses only the JDK: no Spring, Jakarta or Jackson imports.
The web layer validates the request shape, maps JSON to core records and back, and turns exceptions into
problem details. That keeps all business logic testable with plain unit tests and easy to reuse outside
a web service.

## Design decisions

### Eligibility rules

Each rule implements one interface:

```java
public interface EligibilityRule {
    List<EligibilityFinding> evaluate(EligibilityContext context);
}
```

The evaluator always runs every rule and keeps every finding in rule order. A finding has a
machine-readable `ReasonCode` and a message. Each reason code has a severity: a `FAILURE` blocks the
quote, a `FLAG` does not (coverage above the questionnaire threshold is still quoted, but needs a health
questionnaire).

| Rule | Reason codes |
|------|--------------|
| Age on the effective date within the plan's issue ages | `AGE_BELOW_MINIMUM`, `AGE_ABOVE_MAXIMUM` |
| Coverage within plan limits; questionnaire above a threshold | `COVERAGE_BELOW_MINIMUM`, `COVERAGE_ABOVE_MAXIMUM`, `HEALTH_QUESTIONNAIRE_REQUIRED` (flag) |
| Term offered by the plan; terms of 5 years or more only under age 65 | `TERM_NOT_OFFERED`, `TERM_AGE_LIMIT` |
| Effective date from today up to 60 days ahead (inclusive) | `EFFECTIVE_DATE_IN_PAST`, `EFFECTIVE_DATE_TOO_FAR_AHEAD` |

Sample plan limits (fictional):

| Plan | Issue ages | Coverage | Questionnaire above | Terms |
|------|------------|----------|---------------------|-------|
| `STANDARD` | 18 to 69 | 10,000 to 1,000,000 | 500,000 | 1, 3, 5 years |
| `SENIOR` | 50 to 85 | 5,000 to 250,000 | 100,000 | 1, 3 years |

An ineligible request is a normal business answer, so it returns `200` with `eligible: false` and the
reasons. Malformed input returns `400`, and a request the engine cannot price returns `422`.

### Effective-dated rate tables

`src/main/resources/rates/rate-tables.json` holds versions of the rate table. Each version has an
`effectiveFrom` date, a rate per 1,000 of coverage for each age band of each plan, and a factor per plan
term. A quote uses the version with the latest `effectiveFrom` on or before its effective date. A
coverage change uses the version and the issue age of the original policy effective date, because rates
are guaranteed for the term.

The file is read once at start-up and validated before the service accepts traffic: unknown keys are
rejected, age bands must be contiguous, every plan's issue ages and offered terms must be rated in every
version, rates may have at most four decimal places and term factors at most two. I wrote a small strict
JSON reader inside the core for this instead of using Jackson. It keeps the core free of dependencies,
and numbers go straight from their text to `BigDecimal` without ever passing through `double`.

### Rounding policy

All money is `BigDecimal`, and there is exactly one rounding point:

```
annual premium = round_half_even( coverage x ratePerThousand / 1000 x termFactor )   to cents
```

The product is computed exactly and rounded once with `HALF_EVEN`. Two consequences show up in the
tests:

- 250,000 x 2.2105 / 1000 = 552.625 rounds to 552.62 (a tie goes to the even cent; `HALF_UP` would give 552.63).
- 10,000 x 2.2105 x 1.04 / 1000 = 22.9892 rounds to 22.99. Rounding the base premium first
  (22.105 to 22.10) and then applying the factor would give 22.98.

Installments do not round again. Every installment except the last is the annual premium divided by
the count, rounded down to cents, and the last installment is the annual premium minus the others. The
remainder (between zero and count minus one cents) always lands on the last installment, so the
schedule adds up exactly:

```
552.62 monthly   = 11 x 46.05 + 46.07
552.62 weekly    = 51 x 10.62 + 11.00
```

### Billing strategies and dates

Each billing frequency is a `BillingStrategy` that decides only how many installments there are and when
each is due; the amounts come from the shared splitter.

- `ANNUAL`: one payment on the effective date.
- `MONTHLY`: 12 payments on the anniversary day. Each due date is computed from the effective date, not
  from the previous due date, so clamping does not drift: a policy starting 31 January is billed on
  29 February in a leap year, then 31 March, 30 April, and so on.
- `BI_WEEKLY`: 26 payments, 14 days apart. `WEEKLY`: 52 payments, 7 days apart.

Ages are completed years on the effective date. Someone born on 29 February turns a year older on
1 March in common years. "Today" for the effective-date window comes from an injected `Clock` in the
business time zone (`America/Toronto` by default), which also makes the tests deterministic.

### Proration of coverage changes

```
adjustment = round_half_even( (newAnnual - currentAnnual) x daysRemaining / daysInPolicyYear )
```

The day count is actual/actual: `daysInPolicyYear` is the real length of the policy year that contains
the change date, so a policy year that runs through a leap day has 366 days. The change date itself is
billed at the new premium. A positive result is a charge and a negative result is a credit. Policies that
start on 29 February have anniversaries on 28 February in common years, and the engine resolves the
policy year accordingly.

### Why an independent C++ oracle

Golden tests are only as good as their expected values. If the expected values come from running the
code under test, they freeze its bugs. So the expected values in the golden CSV files were derived
independently of the Java implementation, and `tools/oracle` re-derives every one of them in CI.

The oracle is a separate implementation of the same specification (N-version programming): C++17,
integer cents and scaled integers only, no floating point, its own calendar arithmetic, its own JSON and
CSV readers. The only things it shares with the Java code are the data files: the rate table JSON and the
golden CSVs. If the Java code, the oracle and the dataset do not all agree on every row, CI fails. The
verify script also feeds the oracle a deliberately corrupted copy of the dataset and requires it to fail,
so a broken oracle cannot pass silently.

## API

The examples use a quote date of 2026-01-10. The effective date of a new quote must be between today
and 60 days ahead, so adjust the dates when you try them.

### Quote a plan

```bash
curl -s -X POST http://localhost:8080/api/v1/quotes \
  -H 'Content-Type: application/json' \
  -d '{
        "dateOfBirth": "1985-04-12",
        "coverageAmount": 250000,
        "planCode": "STANDARD",
        "termYears": 1,
        "effectiveDate": "2026-02-01",
        "billingFrequency": "MONTHLY"
      }'
```

Response (`200`, installments shortened):

```json
{
  "eligibility": {
    "eligible": true,
    "ageOnEffectiveDate": 40,
    "failures": [],
    "flags": []
  },
  "premium": {
    "currency": "CAD",
    "rateTableEffectiveFrom": "2025-07-01",
    "ratePerThousand": 2.2105,
    "termFactor": 1.00,
    "annualPremium": 552.62,
    "billingFrequency": "MONTHLY",
    "installmentCount": 12,
    "installments": [
      { "sequence": 1, "dueDate": "2026-02-01", "amount": 46.05 },
      { "sequence": 2, "dueDate": "2026-03-01", "amount": 46.05 },
      { "sequence": 12, "dueDate": "2027-01-01", "amount": 46.07 }
    ]
  }
}
```

Request fields: `dateOfBirth`, `coverageAmount` (up to two decimal places), `planCode` (`STANDARD`,
`SENIOR`), `termYears` (1 to 5; the plan decides which terms it offers), `effectiveDate` and
`billingFrequency` (`ANNUAL`, `MONTHLY`, `BI_WEEKLY`, `WEEKLY`). Dates use `yyyy-MM-dd`.

### An ineligible request

A `SENIOR` applicant aged 70 asking for 300,000 over five years, effective 2026-03-20, gets every reason
at once (`200`; the `premium` section is omitted):

```json
{
  "eligibility": {
    "eligible": false,
    "ageOnEffectiveDate": 70,
    "failures": [
      { "code": "COVERAGE_ABOVE_MAXIMUM", "message": "Coverage 300000.00 is above the maximum of 250000.00 for plan SENIOR." },
      { "code": "TERM_NOT_OFFERED", "message": "Plan SENIOR does not offer a 5-year term. Offered terms: [1, 3]." },
      { "code": "TERM_AGE_LIMIT", "message": "Terms of 5 years or more are only available to applicants under 65; age on the effective date is 70." },
      { "code": "EFFECTIVE_DATE_TOO_FAR_AHEAD", "message": "Effective date 2026-03-20 is more than 60 days after the quote date 2026-01-10." }
    ],
    "flags": []
  }
}
```

### Price a mid-term coverage change

```bash
curl -s -X POST http://localhost:8080/api/v1/quotes/coverage-change \
  -H 'Content-Type: application/json' \
  -d '{
        "dateOfBirth": "1985-04-12",
        "planCode": "STANDARD",
        "termYears": 1,
        "policyEffectiveDate": "2026-02-01",
        "currentCoverageAmount": 250000,
        "newCoverageAmount": 300000,
        "changeDate": "2026-08-01"
      }'
```

```json
{
  "eligibility": { "eligible": true, "ageOnEffectiveDate": 40, "failures": [], "flags": [] },
  "adjustment": {
    "currency": "CAD",
    "rateTableEffectiveFrom": "2025-07-01",
    "currentAnnualPremium": 552.62,
    "newAnnualPremium": 663.15,
    "periodStart": "2026-02-01",
    "periodEnd": "2027-02-01",
    "daysInPeriod": 365,
    "daysRemaining": 184,
    "proratedAdjustment": 55.72
  }
}
```

The new coverage goes through the age, coverage and term rules. A change date outside the policy term
returns `422`.

### Errors

Errors use RFC 7807 problem details (`application/problem+json`). A validation failure lists every
invalid field:

```json
{
  "type": "urn:plancalc:problem:invalid-request",
  "title": "Invalid request",
  "status": 400,
  "detail": "The request has 2 invalid field(s).",
  "instance": "/api/v1/quotes",
  "errors": [
    { "field": "coverageAmount", "message": "must be greater than zero" },
    { "field": "planCode", "message": "is required" }
  ]
}
```

| Status | Problem type | When |
|--------|--------------|------|
| 400 | `urn:plancalc:problem:invalid-request` | Bean Validation failed |
| 400 | `urn:plancalc:problem:malformed-request` | Body is not valid JSON, or a value has the wrong format (unknown enum value, bad date, fractional term) |
| 422 | `urn:plancalc:problem:invalid-coverage-change` | Change date outside the policy term |
| 422 | `urn:plancalc:problem:rate-unavailable` | No rate table is in force for the date |
| 500 | `urn:plancalc:problem:internal-error` | Anything unexpected; details are logged, not returned |

### Health

`GET /actuator/health`, plus `/actuator/health/liveness` and `/actuator/health/readiness` for container
orchestrators.

## Running and testing

Requirements: JDK 17 or later and Maven 3.9 or later. The oracle needs a C++17 compiler; CMake is used
when it is installed.

```bash
mvn spring-boot:run           # start on http://localhost:8080
mvn verify                    # unit, golden and MockMvc tests, then package the jar
scripts/verify-golden.sh      # build the C++ oracle and recompute every golden row
```

Configuration (`application.yml`, or environment variables):

| Property | Environment variable | Default |
|----------|----------------------|---------|
| `plancalc.time-zone` | `PLANCALC_TIMEZONE` | `America/Toronto` |
| `plancalc.rate-tables` | `PLANCALC_RATETABLES` | `classpath:rates/rate-tables.json` |
| `server.port` | `SERVER_PORT` | `8080` |

What the tests cover:

- One test class per eligibility rule, including every boundary age, coverage limit and window edge.
- Each billing strategy, with full due-date lists for month ends and leap years.
- The installment splitter, including a randomized check over 20,000 amounts that every schedule sums
  exactly and every remainder is below the installment count in cents.
- Rate table loading and validation, the JSON reader, effective-date lookup, and proration including
  leap-day anniversaries.
- Golden datasets replayed with `@CsvFileSource`: `quotes.csv` (60 rows covering every billing
  frequency, every reason code, leap years, month-end dates, boundary ages, coverage limits, rate table
  boundaries and half-even ties) and `prorations.csv` (15 rows covering 365 and 366-day policy years,
  charges, credits and ties). A separate test fails if the quote dataset drops below 40 rows or stops
  pricing every billing frequency and exercising every reason code.
- `@SpringBootTest` with MockMvc and a fixed clock for the HTTP contract: success, ineligible requests,
  validation, malformed bodies, `422` cases, framework errors in problem-detail format, and health.

## Run with Docker

The `Dockerfile` is a multi-stage build: Maven with Temurin 17 builds the jar, and the runtime image is
`eclipse-temurin:17-jre` running as a non-root user (uid 10001). The image has a health check that calls
the liveness endpoint. `docker-compose.yml` runs the service with that health check, a port mapping, a
read-only root filesystem and a tmpfs for `/tmp`.

As with the API examples, set `effectiveDate` to a date within the next 60 days.

```bash
docker build -t plan-calculation-engine:local .
docker compose up -d --wait          # waits until the container reports healthy

curl -s -X POST http://localhost:8080/api/v1/quotes \
  -H 'Content-Type: application/json' \
  -d '{"dateOfBirth":"1985-04-12","coverageAmount":250000,"planCode":"STANDARD","termYears":1,
       "effectiveDate":"2026-02-01","billingFrequency":"MONTHLY"}'

docker compose ps                    # STATUS shows (healthy)
docker compose down
```

`docker compose up --build` builds and starts in one step. CI lints the Dockerfile with hadolint,
validates the Compose file, builds the image, starts it with Compose, waits for the health check and
sends a quote request to the running container.

## Continuous integration

`.github/workflows/ci.yml` runs four jobs on every push and pull request:

1. **Java build and tests**: `mvn -B verify` on Temurin 17.
2. **C++ golden oracle**: `scripts/verify-golden.sh`.
3. **ShellCheck** on the shell scripts.
4. **Docker image**: hadolint, `docker compose config`, `docker build`, and a smoke test of the
   running container.

## Project layout

```
.
|-- pom.xml
|-- Dockerfile
|-- docker-compose.yml
|-- docker/healthcheck.sh                 container liveness probe
|-- scripts/verify-golden.sh              builds and runs the C++ oracle
|-- tools/oracle/                         independent C++17 implementation
|   |-- CMakeLists.txt
|   `-- src/                              calendar, fixed-point, JSON, CSV, product rules, main
`-- src
    |-- main/java/dev/vineel/plancalc
    |   |-- PlanCalculationEngineApplication.java
    |   |-- config/                       wiring of the core into Spring
    |   |-- web/                          controller, problem details, request and response DTOs
    |   `-- core/                         framework-free business logic
    |       |-- eligibility/              rules, evaluator, reason codes
    |       |-- rating/                   rate tables, reader, premium calculator
    |       |-- billing/                  strategies, schedule, installment splitter
    |       |-- proration/                policy periods and prorated adjustments
    |       |-- plan/                     plan catalog and limits
    |       |-- quote/                    QuoteEngine and its request and result types
    |       |-- money/                    rounding conventions
    |       `-- time/                     age calculation
    |-- main/resources
    |   |-- application.yml
    |   `-- rates/rate-tables.json        fictional rate tables
    `-- test
        |-- java/...                      unit, golden and MockMvc tests
        `-- resources/golden/             quotes.csv, prorations.csv
```

## About the data

The plans, eligibility limits, rate tables, term factors, currency and every row of the golden datasets
are made up for this project. They are shaped like real product data so the edge cases are realistic, but
they are not actuarial figures and do not describe any real insurer's products.

## License

MIT. See [LICENSE](LICENSE).
