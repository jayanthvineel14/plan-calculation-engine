// Proleptic Gregorian calendar arithmetic on plain integers.
//
// days_from_civil / civil_from_days follow Howard Hinnant's public-domain algorithms
// (https://howardhinnant.github.io/date_algorithms.html). Nothing here shares code with the
// Java implementation; that is the point of the oracle.
#pragma once

#include <cstdint>
#include <cstdio>
#include <stdexcept>
#include <string>

namespace oracle {

struct Date {
    std::int64_t year = 0;
    int month = 0;  // 1..12
    int day = 0;    // 1..31
};

inline bool is_leap_year(std::int64_t y) {
    return (y % 4 == 0 && y % 100 != 0) || y % 400 == 0;
}

inline int days_in_month(std::int64_t y, int m) {
    static const int lengths[12] = {31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31};
    return (m == 2 && is_leap_year(y)) ? 29 : lengths[m - 1];
}

// Days since 1970-01-01.
inline std::int64_t days_from_civil(const Date& date) {
    std::int64_t y = date.year;
    const std::int64_t m = date.month;
    const std::int64_t d = date.day;
    y -= m <= 2 ? 1 : 0;
    const std::int64_t era = (y >= 0 ? y : y - 399) / 400;
    const std::int64_t yoe = y - era * 400;                                // [0, 399]
    const std::int64_t doy = (153 * (m > 2 ? m - 3 : m + 9) + 2) / 5 + d - 1;  // [0, 365]
    const std::int64_t doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;        // [0, 146096]
    return era * 146097 + doe - 719468;
}

inline Date civil_from_days(std::int64_t z) {
    z += 719468;
    const std::int64_t era = (z >= 0 ? z : z - 146096) / 146097;
    const std::int64_t doe = z - era * 146097;                                     // [0, 146096]
    const std::int64_t yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;  // [0, 399]
    const std::int64_t doy = doe - (365 * yoe + yoe / 4 - yoe / 100);               // [0, 365]
    const std::int64_t mp = (5 * doy + 2) / 153;                                    // [0, 11]
    const std::int64_t d = doy - (153 * mp + 2) / 5 + 1;                            // [1, 31]
    const std::int64_t m = mp < 10 ? mp + 3 : mp - 9;                               // [1, 12]
    Date out;
    out.year = yoe + era * 400 + (m <= 2 ? 1 : 0);
    out.month = static_cast<int>(m);
    out.day = static_cast<int>(d);
    return out;
}

inline bool operator==(const Date& a, const Date& b) {
    return a.year == b.year && a.month == b.month && a.day == b.day;
}

inline bool operator<(const Date& a, const Date& b) {
    if (a.year != b.year) return a.year < b.year;
    if (a.month != b.month) return a.month < b.month;
    return a.day < b.day;
}

inline Date add_days(const Date& date, std::int64_t days) {
    return civil_from_days(days_from_civil(date) + days);
}

inline std::int64_t days_between(const Date& from, const Date& to) {
    return days_from_civil(to) - days_from_civil(from);
}

// Adds whole months; when the target month is shorter the day is clamped to its last day.
inline Date add_months(const Date& date, std::int64_t months) {
    const std::int64_t total = date.year * 12 + (date.month - 1) + months;
    std::int64_t year = total / 12;
    std::int64_t month0 = total % 12;
    if (month0 < 0) {
        month0 += 12;
        year -= 1;
    }
    Date out;
    out.year = year;
    out.month = static_cast<int>(month0) + 1;
    const int last = days_in_month(out.year, out.month);
    out.day = date.day < last ? date.day : last;
    return out;
}

// Completed years from `from` to `to`; zero when `to` is before `from`.
inline std::int64_t whole_years(const Date& from, const Date& to) {
    if (to < from) return 0;
    std::int64_t years = to.year - from.year;
    if (to.month < from.month || (to.month == from.month && to.day < from.day)) {
        years -= 1;
    }
    return years;
}

inline Date parse_date(const std::string& text) {
    // Strict yyyy-MM-dd.
    if (text.size() != 10 || text[4] != '-' || text[7] != '-') {
        throw std::runtime_error("invalid date '" + text + "'");
    }
    for (std::size_t i = 0; i < text.size(); ++i) {
        if (i != 4 && i != 7 && (text[i] < '0' || text[i] > '9')) {
            throw std::runtime_error("invalid date '" + text + "'");
        }
    }
    Date date;
    date.year = std::stoll(text.substr(0, 4));
    date.month = std::stoi(text.substr(5, 2));
    date.day = std::stoi(text.substr(8, 2));
    if (date.month < 1 || date.month > 12 || date.day < 1 || date.day > days_in_month(date.year, date.month)) {
        throw std::runtime_error("invalid date '" + text + "'");
    }
    return date;
}

inline std::string to_string(const Date& date) {
    char buffer[32];
    std::snprintf(buffer, sizeof buffer, "%04lld-%02d-%02d", static_cast<long long>(date.year), date.month, date.day);
    return buffer;
}

}  // namespace oracle
