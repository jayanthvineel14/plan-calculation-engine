// golden-oracle: recomputes every expected value in the golden CSV files with integer arithmetic and
// reports any disagreement. Exit status: 0 = all rows agree, 1 = at least one mismatch, 2 = usage or
// input error.
#include <cstdint>
#include <exception>
#include <fstream>
#include <iostream>
#include <sstream>
#include <string>
#include <vector>

#include "civil_date.hpp"
#include "csv_table.hpp"
#include "fixed_point.hpp"
#include "json_lite.hpp"
#include "plan_spec.hpp"

namespace {

using oracle::CsvRow;
using oracle::Date;

struct Report {
    std::size_t rows = 0;
    std::size_t mismatches = 0;

    void check(const CsvRow& row, const std::string& column, const std::string& expected, const std::string& actual) {
        if (expected != actual) {
            ++mismatches;
            std::cerr << "MISMATCH " << row["case_id"] << " (line " << row.line() << ") " << column << ": csv='"
                      << expected << "' oracle='" << actual << "'\n";
        }
    }
};

std::string join(const std::vector<std::string>& values) {
    std::string out;
    for (std::size_t i = 0; i < values.size(); ++i) {
        if (i > 0) out += "|";
        out += values[i];
    }
    return out;
}

std::string money(std::int64_t cents) { return oracle::format_scaled(cents, oracle::MONEY_SCALE); }

std::string read_file(const std::string& path) {
    std::ifstream in(path, std::ios::binary);
    if (!in) throw std::runtime_error("cannot open " + path);
    std::ostringstream buffer;
    buffer << in.rdbuf();
    return buffer.str();
}

void check_quotes(const oracle::RateBook& book, const std::string& path, Report& report) {
    oracle::CsvTable table(path);
    for (const CsvRow& row : table.rows()) {
        ++report.rows;
        const Date as_of = oracle::parse_date(row["quote_date"]);
        const Date dob = oracle::parse_date(row["date_of_birth"]);
        const Date effective = oracle::parse_date(row["effective_date"]);
        const std::string plan = row["plan_code"];
        const int term = std::stoi(row["term_years"]);
        const std::int64_t coverage = oracle::parse_scaled(row["coverage_amount"], oracle::MONEY_SCALE);
        const std::int64_t age = oracle::whole_years(dob, effective);

        const oracle::Findings findings = oracle::evaluate(plan, age, coverage, term, &effective, &as_of);
        report.check(row, "expected_eligible", row["expected_eligible"], findings.eligible() ? "true" : "false");
        report.check(row, "expected_failures", row["expected_failures"], join(findings.failures));
        report.check(row, "expected_flags", row["expected_flags"], join(findings.flags));
        report.check(row, "expected_age", row["expected_age"], std::to_string(age));

        const char* priced_columns[] = {"expected_rate_version", "expected_rate_per_thousand",
                                        "expected_term_factor", "expected_annual_premium",
                                        "expected_installment_count", "expected_installment_amount",
                                        "expected_last_amount", "expected_first_due",
                                        "expected_second_due", "expected_last_due"};
        if (!findings.eligible()) {
            for (const char* column : priced_columns) report.check(row, column, row[column], "");
            continue;
        }

        const oracle::Rating rating = oracle::rate(book, plan, age, coverage, term, effective);
        const oracle::Schedule plan_schedule = oracle::schedule(row["billing_frequency"], rating.annual_cents, effective);
        const std::size_t count = plan_schedule.cents.size();

        std::int64_t total = 0;
        for (std::int64_t cents : plan_schedule.cents) total += cents;
        report.check(row, "schedule total", money(rating.annual_cents), money(total));
        for (std::size_t i = 1; i + 1 < count; ++i) {
            report.check(row, "regular installments", money(plan_schedule.cents[0]), money(plan_schedule.cents[i]));
        }

        report.check(row, "expected_rate_version", row["expected_rate_version"], rating.version->effective_from_text);
        report.check(row, "expected_rate_per_thousand", row["expected_rate_per_thousand"],
                     oracle::format_scaled(rating.rate_e4, oracle::RATE_SCALE));
        report.check(row, "expected_term_factor", row["expected_term_factor"],
                     oracle::format_scaled(rating.factor_e2, oracle::FACTOR_SCALE));
        report.check(row, "expected_annual_premium", row["expected_annual_premium"], money(rating.annual_cents));
        report.check(row, "expected_installment_count", row["expected_installment_count"], std::to_string(count));
        report.check(row, "expected_installment_amount", row["expected_installment_amount"],
                     money(plan_schedule.cents.front()));
        report.check(row, "expected_last_amount", row["expected_last_amount"], money(plan_schedule.cents.back()));
        report.check(row, "expected_first_due", row["expected_first_due"], oracle::to_string(plan_schedule.due.front()));
        report.check(row, "expected_second_due", row["expected_second_due"],
                     count > 1 ? oracle::to_string(plan_schedule.due[1]) : "");
        report.check(row, "expected_last_due", row["expected_last_due"], oracle::to_string(plan_schedule.due.back()));
    }
}

void check_prorations(const oracle::RateBook& book, const std::string& path, Report& report) {
    oracle::CsvTable table(path);
    for (const CsvRow& row : table.rows()) {
        ++report.rows;
        const Date dob = oracle::parse_date(row["date_of_birth"]);
        const Date effective = oracle::parse_date(row["policy_effective_date"]);
        const Date change = oracle::parse_date(row["change_date"]);
        const std::string plan = row["plan_code"];
        const int term = std::stoi(row["term_years"]);
        const std::int64_t current = oracle::parse_scaled(row["current_coverage"], oracle::MONEY_SCALE);
        const std::int64_t proposed = oracle::parse_scaled(row["new_coverage"], oracle::MONEY_SCALE);
        const std::int64_t age = oracle::whole_years(dob, effective);

        if (change < effective || !(change < oracle::add_months(effective, 12 * static_cast<std::int64_t>(term)))) {
            report.check(row, "change_date", "inside the policy term", "outside the policy term");
            continue;
        }
        const oracle::Findings findings = oracle::evaluate(plan, age, proposed, term, nullptr, nullptr);
        report.check(row, "eligibility", "", join(findings.failures));
        if (!findings.eligible()) continue;
        report.check(row, "expected_flags", row["expected_flags"], join(findings.flags));
        report.check(row, "expected_age", row["expected_age"], std::to_string(age));

        // Rates and issue age are locked to the policy effective date.
        const oracle::Rating before = oracle::rate(book, plan, age, current, term, effective);
        const oracle::Rating after = oracle::rate(book, plan, age, proposed, term, effective);
        const oracle::PolicyYear year = oracle::policy_year(effective, change);
        const std::int64_t days = oracle::days_between(year.start, year.end);
        const std::int64_t remaining = oracle::days_between(change, year.end);
        const std::int64_t adjustment = oracle::divide_half_even(
            oracle::checked_mul(after.annual_cents - before.annual_cents, remaining), days);

        report.check(row, "expected_rate_version", row["expected_rate_version"], before.version->effective_from_text);
        report.check(row, "expected_current_annual_premium", row["expected_current_annual_premium"],
                     money(before.annual_cents));
        report.check(row, "expected_new_annual_premium", row["expected_new_annual_premium"], money(after.annual_cents));
        report.check(row, "expected_period_start", row["expected_period_start"], oracle::to_string(year.start));
        report.check(row, "expected_period_end", row["expected_period_end"], oracle::to_string(year.end));
        report.check(row, "expected_days_in_period", row["expected_days_in_period"], std::to_string(days));
        report.check(row, "expected_days_remaining", row["expected_days_remaining"], std::to_string(remaining));
        report.check(row, "expected_adjustment", row["expected_adjustment"], money(adjustment));
    }
}

int usage() {
    std::cerr << "usage: golden-oracle --rates <rate-tables.json> [--quotes <quotes.csv>] "
                 "[--prorations <prorations.csv>]\n";
    return 2;
}

}  // namespace

int main(int argc, char** argv) {
    std::string rates_path;
    std::string quotes_path;
    std::string prorations_path;
    for (int i = 1; i < argc; ++i) {
        const std::string arg = argv[i];
        if (i + 1 >= argc) return usage();
        if (arg == "--rates") rates_path = argv[++i];
        else if (arg == "--quotes") quotes_path = argv[++i];
        else if (arg == "--prorations") prorations_path = argv[++i];
        else return usage();
    }
    if (rates_path.empty() || (quotes_path.empty() && prorations_path.empty())) return usage();

    try {
        const oracle::RateBook book(oracle::JsonReader(read_file(rates_path)).parse());
        bool failed = false;
        if (!quotes_path.empty()) {
            Report report;
            check_quotes(book, quotes_path, report);
            std::cout << "quotes:     " << report.rows << " rows checked, " << report.mismatches << " mismatches\n";
            failed = failed || report.mismatches > 0 || report.rows == 0;
        }
        if (!prorations_path.empty()) {
            Report report;
            check_prorations(book, prorations_path, report);
            std::cout << "prorations: " << report.rows << " rows checked, " << report.mismatches << " mismatches\n";
            failed = failed || report.mismatches > 0 || report.rows == 0;
        }
        return failed ? 1 : 0;
    } catch (const std::exception& e) {
        std::cerr << "error: " << e.what() << "\n";
        return 2;
    }
}
