// Independent restatement of the product rules, written from the specification rather than from the
// Java code. Amounts are integer cents, rates are scaled by 10^4 and term factors by 10^2.
#pragma once

#include <cstdint>
#include <map>
#include <stdexcept>
#include <string>
#include <vector>

#include "civil_date.hpp"
#include "fixed_point.hpp"
#include "json_lite.hpp"

namespace oracle {

constexpr int RATE_SCALE = 4;
constexpr int FACTOR_SCALE = 2;
constexpr int MONEY_SCALE = 2;

struct PlanLimits {
    int min_age;
    int max_age;
    std::int64_t min_coverage_cents;
    std::int64_t max_coverage_cents;
    std::int64_t questionnaire_threshold_cents;
    std::vector<int> terms;
};

inline const PlanLimits& plan_limits(const std::string& plan) {
    static const PlanLimits standard{18, 69, 1000000, 100000000, 50000000, {1, 3, 5}};
    static const PlanLimits senior{50, 85, 500000, 25000000, 10000000, {1, 3}};
    if (plan == "STANDARD") return standard;
    if (plan == "SENIOR") return senior;
    throw std::runtime_error("unknown plan " + plan);
}

constexpr int LONG_TERM_YEARS = 5;        // terms of this length or longer ...
constexpr int LONG_TERM_AGE_LIMIT = 65;   // ... require an age below this on the effective date
constexpr std::int64_t MAX_DAYS_AHEAD = 60;

struct Findings {
    std::vector<std::string> failures;
    std::vector<std::string> flags;
    bool eligible() const { return failures.empty(); }
};

// Rules run in a fixed order and every finding is kept.
inline Findings evaluate(const std::string& plan, std::int64_t age, std::int64_t coverage_cents, int term,
                         const Date* effective, const Date* as_of) {
    const PlanLimits& limits = plan_limits(plan);
    Findings out;
    if (age < limits.min_age) {
        out.failures.push_back("AGE_BELOW_MINIMUM");
    } else if (age > limits.max_age) {
        out.failures.push_back("AGE_ABOVE_MAXIMUM");
    }
    if (coverage_cents < limits.min_coverage_cents) {
        out.failures.push_back("COVERAGE_BELOW_MINIMUM");
    } else if (coverage_cents > limits.max_coverage_cents) {
        out.failures.push_back("COVERAGE_ABOVE_MAXIMUM");
    } else if (coverage_cents > limits.questionnaire_threshold_cents) {
        out.flags.push_back("HEALTH_QUESTIONNAIRE_REQUIRED");
    }
    bool offered = false;
    for (int t : limits.terms) offered = offered || t == term;
    if (!offered) out.failures.push_back("TERM_NOT_OFFERED");
    if (term >= LONG_TERM_YEARS && age >= LONG_TERM_AGE_LIMIT) out.failures.push_back("TERM_AGE_LIMIT");
    if (effective != nullptr && as_of != nullptr) {
        if (*effective < *as_of) {
            out.failures.push_back("EFFECTIVE_DATE_IN_PAST");
        } else if (days_between(*as_of, *effective) > MAX_DAYS_AHEAD) {
            out.failures.push_back("EFFECTIVE_DATE_TOO_FAR_AHEAD");
        }
    }
    return out;
}

struct Band {
    int min_age;
    int max_age;
    std::int64_t rate_e4;
};

struct RateVersion {
    Date effective_from;
    std::string effective_from_text;
    std::map<int, std::int64_t> factor_e2;
    std::map<std::string, std::vector<Band>> bands;
};

class RateBook {
public:
    explicit RateBook(const Json& root) {
        for (const Json& node : root.at("versions").items) {
            RateVersion version;
            version.effective_from_text = node.at("effectiveFrom").text;
            version.effective_from = parse_date(version.effective_from_text);
            const Json& factors = node.at("termFactors");
            for (std::size_t i = 0; i < factors.keys.size(); ++i) {
                version.factor_e2[std::stoi(factors.keys[i])] = parse_scaled(factors.items[i].text, FACTOR_SCALE);
            }
            const Json& plans = node.at("plans");
            for (std::size_t i = 0; i < plans.keys.size(); ++i) {
                std::vector<Band>& bands = version.bands[plans.keys[i]];
                for (const Json& band : plans.items[i].items) {
                    bands.push_back(Band{std::stoi(band.at("minAge").text), std::stoi(band.at("maxAge").text),
                                         parse_scaled(band.at("ratePerThousand").text, RATE_SCALE)});
                }
            }
            versions_.push_back(version);
        }
        if (versions_.empty()) throw std::runtime_error("rate file has no versions");
    }

    // Latest version whose effectiveFrom is on or before `date`.
    const RateVersion& version_for(const Date& date) const {
        const RateVersion* best = nullptr;
        for (const RateVersion& v : versions_) {
            if (!(date < v.effective_from) && (best == nullptr || best->effective_from < v.effective_from)) {
                best = &v;
            }
        }
        if (best == nullptr) throw std::runtime_error("no rate version in force on " + to_string(date));
        return *best;
    }

private:
    std::vector<RateVersion> versions_;
};

struct Rating {
    const RateVersion* version;
    std::int64_t rate_e4;
    std::int64_t factor_e2;
    std::int64_t annual_cents;
};

// annual = coverage x rate / 1000 x factor, rounded half-even to cents once.
// cents = coverage_cents x rate_e4 x factor_e2 / 10^9.
inline Rating rate(const RateBook& book, const std::string& plan, std::int64_t age, std::int64_t coverage_cents,
                   int term, const Date& rate_date) {
    const RateVersion& version = book.version_for(rate_date);
    const auto bands = version.bands.find(plan);
    if (bands == version.bands.end()) throw std::runtime_error("plan " + plan + " is not rated");
    std::int64_t rate_e4 = -1;
    for (const Band& band : bands->second) {
        if (age >= band.min_age && age <= band.max_age) rate_e4 = band.rate_e4;
    }
    const auto factor = version.factor_e2.find(term);
    if (rate_e4 < 0 || factor == version.factor_e2.end()) throw std::runtime_error("no rate for request");
    const std::int64_t numerator = checked_mul(checked_mul(coverage_cents, rate_e4), factor->second);
    return Rating{&version, rate_e4, factor->second, divide_half_even(numerator, pow10(9))};
}

struct Schedule {
    std::vector<Date> due;
    std::vector<std::int64_t> cents;
};

inline Schedule schedule(const std::string& frequency, std::int64_t annual_cents, const Date& effective) {
    int count = 0;
    if (frequency == "ANNUAL") count = 1;
    else if (frequency == "MONTHLY") count = 12;
    else if (frequency == "BI_WEEKLY") count = 26;
    else if (frequency == "WEEKLY") count = 52;
    else throw std::runtime_error("unknown frequency " + frequency);

    Schedule out;
    const std::int64_t regular = annual_cents / count;  // non-negative, so this rounds down
    for (int i = 0; i < count; ++i) {
        if (frequency == "MONTHLY") {
            out.due.push_back(add_months(effective, i));
        } else if (frequency == "BI_WEEKLY") {
            out.due.push_back(add_days(effective, 14 * static_cast<std::int64_t>(i)));
        } else if (frequency == "WEEKLY") {
            out.due.push_back(add_days(effective, 7 * static_cast<std::int64_t>(i)));
        } else {
            out.due.push_back(effective);
        }
        out.cents.push_back(i + 1 < count ? regular : annual_cents - regular * (count - 1));
    }
    return out;
}

struct PolicyYear {
    Date start;
    Date end;
};

// Anniversaries are effective + k years with the day clamped (29 Feb -> 28 Feb in common years).
inline PolicyYear policy_year(const Date& effective, const Date& date) {
    std::int64_t k = 0;
    while (!(date < add_months(effective, 12 * (k + 1)))) ++k;
    return PolicyYear{add_months(effective, 12 * k), add_months(effective, 12 * (k + 1))};
}

}  // namespace oracle
