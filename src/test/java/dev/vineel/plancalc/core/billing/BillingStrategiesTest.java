package dev.vineel.plancalc.core.billing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BillingStrategiesTest {

    @ParameterizedTest(name = "{0} has {1} installments")
    @CsvSource({"ANNUAL, 1", "MONTHLY, 12", "BI_WEEKLY, 26", "WEEKLY, 52"})
    void defaultsCoverEveryFrequency(BillingFrequency frequency, int installments) {
        BillingStrategy strategy = BillingStrategies.defaults().forFrequency(frequency);
        assertEquals(frequency, strategy.frequency());
        assertEquals(installments, strategy.installmentCount());
    }

    @Test
    void rejectsMissingOrDuplicateStrategies() {
        assertThrows(IllegalArgumentException.class, () -> new BillingStrategies(List.of(
                new AnnualBillingStrategy(), new MonthlyBillingStrategy(), new WeeklyBillingStrategy())));
        assertThrows(IllegalArgumentException.class, () -> new BillingStrategies(List.of(
                new AnnualBillingStrategy(), new MonthlyBillingStrategy(), new BiWeeklyBillingStrategy(),
                new WeeklyBillingStrategy(), new WeeklyBillingStrategy())));
    }
}
