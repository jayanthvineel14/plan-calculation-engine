package dev.vineel.plancalc.core.proration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PolicyPeriodTest {

    @ParameterizedTest(name = "policy from {0}, date {1} -> [{2}, {3}) {4} days")
    @CsvSource({
            "2026-02-01, 2026-02-01, 2026-02-01, 2027-02-01, 365",
            "2026-02-01, 2027-01-31, 2026-02-01, 2027-02-01, 365",
            "2026-02-01, 2027-02-01, 2027-02-01, 2028-02-01, 365",
            "2026-02-01, 2028-05-20, 2028-02-01, 2029-02-01, 366",
            "2027-06-01, 2027-12-01, 2027-06-01, 2028-06-01, 366",
            "2028-03-01, 2028-09-01, 2028-03-01, 2029-03-01, 365",
            "2024-02-29, 2025-02-27, 2024-02-29, 2025-02-28, 365",
            "2024-02-29, 2025-02-28, 2025-02-28, 2026-02-28, 365",
            "2024-02-29, 2027-12-15, 2027-02-28, 2028-02-29, 366",
            "2024-02-29, 2028-02-28, 2027-02-28, 2028-02-29, 366",
            "2024-02-29, 2028-02-29, 2028-02-29, 2029-02-28, 365"
    })
    void findsThePolicyYearContainingADate(LocalDate effective, LocalDate date, LocalDate start, LocalDate end,
            long days) {
        PolicyPeriod period = PolicyPeriod.policyYearContaining(effective, date);
        assertEquals(new PolicyPeriod(start, end), period);
        assertEquals(days, period.lengthInDays());
    }

    @ParameterizedTest(name = "policy effective {0}")
    @ValueSource(strings = {"2024-02-29", "2024-01-31", "2023-03-01", "2026-12-31", "2025-02-28"})
    void everyDateFallsInExactlyOneAnniversaryYear(String effectiveText) {
        LocalDate effective = LocalDate.parse(effectiveText);
        for (LocalDate date = effective; date.isBefore(effective.plusYears(8)); date = date.plusDays(1)) {
            PolicyPeriod period = PolicyPeriod.policyYearContaining(effective, date);
            assertTrue(period.contains(date), date + " not in " + period);
            // plusYears keeps the month and only clamps the day, so the anniversary number is the year difference
            long years = period.start().getYear() - effective.getYear();
            assertEquals(effective.plusYears(years), period.start(), "start is an anniversary for " + date);
            assertEquals(effective.plusYears(years + 1), period.end(), "end is the next anniversary for " + date);
            long length = period.lengthInDays();
            assertTrue(length == 365 || length == 366, "length " + length + " for " + date);
        }
    }

    @Test
    void rejectsDatesBeforeThePolicyAndEmptyPeriods() {
        assertThrows(IllegalArgumentException.class,
                () -> PolicyPeriod.policyYearContaining(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 31)));
        assertThrows(IllegalArgumentException.class,
                () -> new PolicyPeriod(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 1)));
    }

    @Test
    void containsIsHalfOpen() {
        PolicyPeriod period = new PolicyPeriod(LocalDate.of(2026, 2, 1), LocalDate.of(2027, 2, 1));
        assertTrue(period.contains(LocalDate.of(2026, 2, 1)));
        assertTrue(period.contains(LocalDate.of(2027, 1, 31)));
        assertTrue(!period.contains(LocalDate.of(2027, 2, 1)));
        assertTrue(!period.contains(LocalDate.of(2026, 1, 31)));
    }
}
