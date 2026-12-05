package dev.vineel.plancalc.core.billing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstallmentSplitterTest {

    @ParameterizedTest(name = "{0} / {1} -> {2} regular, {3} last")
    @CsvSource({
            "552.62, 12, 46.05, 46.07",
            "552.62, 26, 21.25, 21.37",
            "552.62, 52, 10.62, 11.00",
            "1200.00, 12, 100.00, 100.00",
            "213.19, 52, 4.09, 4.60",
            "128.17, 26, 4.92, 5.17",
            "0.30, 52, 0.00, 0.30",
            "0.00, 12, 0.00, 0.00",
            "100, 3, 33.33, 33.34",
            "552.62, 1, 552.62, 552.62"
    })
    void putsTheRemainderOnTheLastInstallment(BigDecimal total, int count, BigDecimal regular, BigDecimal last) {
        List<BigDecimal> amounts = InstallmentSplitter.split(total, count);

        assertEquals(count, amounts.size());
        for (int i = 0; i < count - 1; i++) {
            assertEquals(regular, amounts.get(i), "installment " + (i + 1));
        }
        assertEquals(last, amounts.get(count - 1));
        assertEquals(total.setScale(2), sum(amounts));
    }

    @Test
    void alwaysAddsUpExactly() {
        Random random = new Random(20_260_101L);
        int[] counts = {1, 2, 3, 7, 12, 26, 52, 365};
        for (int run = 0; run < 20_000; run++) {
            BigDecimal total = BigDecimal.valueOf(random.nextInt(100_000_000), 2);
            int count = counts[random.nextInt(counts.length)];
            List<BigDecimal> amounts = InstallmentSplitter.split(total, count);

            assertEquals(total, sum(amounts), total + " split " + count + " ways");
            BigDecimal regular = amounts.get(0);
            BigDecimal remainder = amounts.get(count - 1).subtract(regular);
            assertTrue(remainder.signum() >= 0, "last installment is never smaller");
            assertTrue(remainder.compareTo(BigDecimal.valueOf(count - 1L, 2)) <= 0, "remainder below count cents");
            for (BigDecimal amount : amounts) {
                assertEquals(2, amount.scale());
            }
            for (int i = 1; i < count - 1; i++) {
                assertEquals(regular, amounts.get(i));
            }
        }
    }

    @Test
    void rejectsInvalidInput() {
        assertThrows(IllegalArgumentException.class, () -> InstallmentSplitter.split(new BigDecimal("-1.00"), 12));
        assertThrows(IllegalArgumentException.class, () -> InstallmentSplitter.split(new BigDecimal("1.001"), 12));
        assertThrows(IllegalArgumentException.class, () -> InstallmentSplitter.split(new BigDecimal("1.00"), 0));
        assertThrows(NullPointerException.class, () -> InstallmentSplitter.split(null, 12));
    }

    private static BigDecimal sum(List<BigDecimal> amounts) {
        return amounts.stream().reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }
}
