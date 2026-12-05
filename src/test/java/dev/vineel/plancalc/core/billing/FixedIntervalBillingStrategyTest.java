package dev.vineel.plancalc.core.billing;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FixedIntervalBillingStrategyTest {

    @Test
    void weeklyHasFiftyTwoPaymentsSevenDaysApart() {
        LocalDate effective = LocalDate.of(2028, 2, 20);
        InstallmentSchedule schedule = new WeeklyBillingStrategy().schedule(new BigDecimal("236.43"), effective);

        List<Installment> installments = schedule.installments();
        assertEquals(52, installments.size());
        assertEquals(effective, installments.get(0).dueDate());
        assertEquals(LocalDate.of(2028, 2, 27), installments.get(1).dueDate());
        assertEquals(LocalDate.of(2028, 3, 5), installments.get(2).dueDate());
        assertEquals(LocalDate.of(2029, 2, 11), installments.get(51).dueDate());
        assertIntervals(installments, 7);
        assertEquals(new BigDecimal("4.54"), installments.get(0).amount());
        assertEquals(new BigDecimal("4.89"), installments.get(51).amount());
        assertEquals(new BigDecimal("236.43"), schedule.total());
    }

    @Test
    void biWeeklyHasTwentySixPaymentsFourteenDaysApart() {
        LocalDate effective = LocalDate.of(2024, 2, 15);
        InstallmentSchedule schedule = new BiWeeklyBillingStrategy().schedule(new BigDecimal("419.56"), effective);

        List<Installment> installments = schedule.installments();
        assertEquals(26, installments.size());
        assertEquals(LocalDate.of(2024, 2, 29), installments.get(1).dueDate());
        assertEquals(LocalDate.of(2024, 3, 14), installments.get(2).dueDate());
        assertEquals(LocalDate.of(2025, 1, 30), installments.get(25).dueDate());
        assertIntervals(installments, 14);
        assertEquals(new BigDecimal("16.13"), installments.get(0).amount());
        assertEquals(new BigDecimal("16.31"), installments.get(25).amount());
        assertEquals(new BigDecimal("419.56"), schedule.total());
    }

    @Test
    void annualIsASinglePaymentOnTheEffectiveDate() {
        LocalDate effective = LocalDate.of(2028, 2, 29);
        InstallmentSchedule schedule = new AnnualBillingStrategy().schedule(new BigDecimal("1884.00"), effective);

        assertEquals(1, schedule.count());
        assertEquals(new Installment(1, effective, new BigDecimal("1884.00")), schedule.installments().get(0));
        assertThrows(IllegalArgumentException.class, () -> new AnnualBillingStrategy().dueDate(effective, 1));
    }

    @Test
    void rejectsIndexOutsideTheSchedule() {
        LocalDate effective = LocalDate.of(2026, 1, 1);
        assertThrows(IllegalArgumentException.class, () -> new WeeklyBillingStrategy().dueDate(effective, 52));
        assertThrows(IllegalArgumentException.class, () -> new BiWeeklyBillingStrategy().dueDate(effective, 26));
    }

    private static void assertIntervals(List<Installment> installments, long days) {
        for (int i = 1; i < installments.size(); i++) {
            assertEquals(days, ChronoUnit.DAYS.between(installments.get(i - 1).dueDate(), installments.get(i).dueDate()));
            assertEquals(i + 1, installments.get(i).sequence());
        }
    }
}
