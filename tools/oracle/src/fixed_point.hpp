// Fixed-point decimals held as scaled 64-bit integers. No floating point anywhere.
#pragma once

#include <cstdint>
#include <limits>
#include <stdexcept>
#include <string>

namespace oracle {

inline std::int64_t pow10(int exponent) {
    std::int64_t value = 1;
    for (int i = 0; i < exponent; ++i) value *= 10;
    return value;
}

inline std::int64_t checked_mul(std::int64_t a, std::int64_t b) {
    if (a == 0 || b == 0) return 0;
    const std::int64_t max = std::numeric_limits<std::int64_t>::max();
    const std::int64_t abs_a = a < 0 ? -a : a;
    const std::int64_t abs_b = b < 0 ? -b : b;
    if (abs_a > max / abs_b) {
        throw std::overflow_error("64-bit overflow in " + std::to_string(a) + " * " + std::to_string(b));
    }
    return a * b;
}

// Parses a plain decimal such as "-12.345" into an integer scaled by 10^scale.
// More fractional digits than `scale` is an error unless the extra digits are zeros.
// Exponent notation is rejected; the data files never use it.
inline std::int64_t parse_scaled(const std::string& text, int scale) {
    std::size_t pos = 0;
    bool negative = false;
    if (pos < text.size() && (text[pos] == '-' || text[pos] == '+')) {
        negative = text[pos] == '-';
        ++pos;
    }
    std::int64_t integer_part = 0;
    std::size_t integer_digits = 0;
    while (pos < text.size() && text[pos] >= '0' && text[pos] <= '9') {
        integer_part = checked_mul(integer_part, 10) + (text[pos] - '0');
        ++pos;
        ++integer_digits;
    }
    std::int64_t fraction = 0;
    int fraction_digits = 0;
    if (pos < text.size() && text[pos] == '.') {
        ++pos;
        while (pos < text.size() && text[pos] >= '0' && text[pos] <= '9') {
            const int digit = text[pos] - '0';
            if (fraction_digits < scale) {
                fraction = fraction * 10 + digit;
                ++fraction_digits;
            } else if (digit != 0) {
                throw std::runtime_error("'" + text + "' has more than " + std::to_string(scale) + " decimal places");
            }
            ++pos;
        }
    }
    if (integer_digits == 0 || pos != text.size()) {
        throw std::runtime_error("invalid decimal '" + text + "'");
    }
    while (fraction_digits < scale) {
        fraction *= 10;
        ++fraction_digits;
    }
    const std::int64_t value = checked_mul(integer_part, pow10(scale)) + fraction;
    return negative ? -value : value;
}

// Formats a scaled integer with exactly `scale` decimal places, e.g. (-4724, 2) -> "-47.24".
inline std::string format_scaled(std::int64_t value, int scale) {
    const bool negative = value < 0;
    const std::int64_t magnitude = negative ? -value : value;
    const std::int64_t unit = pow10(scale);
    std::string fraction = std::to_string(magnitude % unit);
    while (static_cast<int>(fraction.size()) < scale) fraction.insert(fraction.begin(), '0');
    std::string out = (negative ? "-" : "") + std::to_string(magnitude / unit);
    if (scale > 0) out += "." + fraction;
    return out;
}

// numerator / denominator rounded half to even (banker's rounding), denominator > 0.
inline std::int64_t divide_half_even(std::int64_t numerator, std::int64_t denominator) {
    if (denominator <= 0) throw std::invalid_argument("denominator must be positive");
    const bool negative = numerator < 0;
    const std::int64_t magnitude = negative ? -numerator : numerator;
    std::int64_t quotient = magnitude / denominator;
    const std::int64_t remainder = magnitude % denominator;
    const std::int64_t twice = remainder * 2;
    if (twice > denominator || (twice == denominator && quotient % 2 == 1)) {
        quotient += 1;
    }
    return negative ? -quotient : quotient;
}

}  // namespace oracle
