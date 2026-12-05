package dev.vineel.plancalc.core.billing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MonthlyBillingStrategyTest {

    private final MonthlyBillingStrategy strategy = new MonthlyBillingStrategy();

    @Test
    void januaryThirtyFirstInALeapYear() {
        assertEquals(List.of(
                        "2028-01-31", "2028-02-29", "2028-03-31", "2028-04-30", "2028-05-31", "2028-06-30",
                        "2028-07-31", "2028-08-31", "2028-09-30", "2028-10-31", "2028-11-30", "2028-12-31"),
                dueDates(LocalDate.of(2028, 1, 31)));
    }

    @Test
    void januaryThirtyFirstInACommonYearReturnsToTheThirtyFirst() {
        List<String> dates = dueDates(LocalDate.of(2026, 1, 31));
        assertEquals("2026-02-28", dates.get(1));
        assertEquals("2026-03-31", dates.get(2));
        assertEquals("2026-12-31", dates.get(11));
    }

    @Test
    void leapDayAnniversary() {
        assertEquals(List.of(
                        "2024-02-29", "2024-03-29", "2024-04-29", "2024-05-29", "2024-06-29", "2024-07-29",
                        "2024-08-29", "2024-09-29", "2024-10-29", "2024-11-29", "2024-12-29", "2025-01-29"),
                dueDates(LocalDate.of(2024, 2, 29)));
    }

    @ParameterizedTest(name = "effective {0}: installment {1} due {2}")
    @CsvSource({
            "2026-08-31, 1, 2026-08-31",
            "2026-08-31, 2, 2026-09-30",
            "2026-08-31, 3, 2026-10-31",
            "2026-08-31, 7, 2027-02-28",
            "2026-08-31, 8, 2027-03-31",
            "2026-10-30, 5, 2027-02-28",
            "2026-10-30, 6, 2027-03-30",
            "2027-03-31, 12, 2028-02-29",
            "2027-12-31, 3, 2028-02-29",
            "2027-12-31, 12, 2028-11-30",
            "2026-01-29, 2, 2026-02-28",
            "2026-01-29, 3, 2026-03-29"
    })
    void clampsToMonthEndWithoutDrifting(LocalDate effective, int sequence, LocalDate expected) {
        assertEquals(expected, strategy.dueDate(effective, sequence - 1));
    }

    @Test
    void buildsTwelveInstallmentsThatAddUpToThePremium() {
        InstallmentSchedule schedule = strategy.schedule(new BigDecimal("552.62"), LocalDate.of(2026, 2, 1));

        assertEquals(BillingFrequency.MONTHLY, schedule.frequency());
        assertEquals(12, schedule.count());
        assertEquals(new BigDecimal("46.05"), schedule.installments().get(0).amount());
        assertEquals(new BigDecimal("46.07"), schedule.installments().get(11).amount());
        assertEquals(new BigDecimal("552.62"), schedule.total());
        assertEquals(1, schedule.installments().get(0).sequence());
        assertEquals(12, schedule.installments().get(11).sequence());
        assertEquals(LocalDate.of(2027, 1, 1), schedule.installments().get(11).dueDate());
    }

    @Test
    void rejectsIndexOutsideTheSchedule() {
        assertThrows(IllegalArgumentException.class, () -> strategy.dueDate(LocalDate.of(2026, 1, 1), 12));
        assertThrows(IllegalArgumentException.class, () -> strategy.dueDate(LocalDate.of(2026, 1, 1), -1));
    }

    private List<String> dueDates(LocalDate effective) {
        return strategy.schedule(new BigDecimal("120.00"), effective).installments().stream()
                .map(i -> i.dueDate().toString())
                .toList();
    }
}
