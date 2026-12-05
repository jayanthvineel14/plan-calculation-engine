package dev.vineel.plancalc.core.billing;

import dev.vineel.plancalc.core.money.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Splits an amount into installments that always add up to the amount.
 *
 * <p>Every installment except the last is {@code total / count} rounded down to cents. The last installment is
 * {@code total - (count - 1) x regular}, so it carries the remainder (between zero and {@code count - 1}
 * cents). No value is created or lost, which is why this step does not count as a second rounding point.
 */
public final class InstallmentSplitter {

    private InstallmentSplitter() {
    }

    /**
     * @param total amount to split, non-negative with at most two decimal places
     * @param count number of installments, at least one
     * @return {@code count} amounts at scale two whose sum equals {@code total}
     */
    public static List<BigDecimal> split(BigDecimal total, int count) {
        BigDecimal amount = Money.requireNonNegativeCents(total, "total");
        if (count < 1) {
            throw new IllegalArgumentException("count must be at least 1");
        }
        BigDecimal regular = amount.divide(BigDecimal.valueOf(count), Money.SCALE, RoundingMode.DOWN);
        BigDecimal last = amount.subtract(regular.multiply(BigDecimal.valueOf(count - 1L)));
        List<BigDecimal> amounts = new ArrayList<>(count);
        for (int i = 0; i < count - 1; i++) {
            amounts.add(regular);
        }
        amounts.add(last);
        return List.copyOf(amounts);
    }
}
