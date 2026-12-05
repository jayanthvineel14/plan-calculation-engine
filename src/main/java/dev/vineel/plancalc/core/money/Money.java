package dev.vineel.plancalc.core.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Money conventions shared by the calculation core.
 *
 * <p>All amounts are {@link BigDecimal} values in a single currency, held at a scale of two (cents).
 * The only place where precision is given up is {@link #roundToCents(BigDecimal)}, which applies
 * banker's rounding ({@link RoundingMode#HALF_EVEN}) to an exact intermediate value.
 */
public final class Money {

    /** Number of decimal places carried by every monetary amount. */
    public static final int SCALE = 2;

    /** Rounding mode of the single rounding point. */
    public static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;

    private Money() {
    }

    /**
     * Rounds an exact amount to cents. Callers must pass the unrounded value so that rounding
     * happens exactly once per calculation.
     */
    public static BigDecimal roundToCents(BigDecimal exactAmount) {
        Objects.requireNonNull(exactAmount, "exactAmount");
        return exactAmount.setScale(SCALE, ROUNDING);
    }

    /**
     * Returns {@code amount} at scale two, rejecting values that carry fractions of a cent.
     *
     * @throws IllegalArgumentException if the amount has non-zero digits beyond the second decimal place
     */
    public static BigDecimal requireCents(BigDecimal amount, String name) {
        Objects.requireNonNull(amount, name);
        try {
            return amount.setScale(SCALE, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(
                    name + " must not have more than " + SCALE + " decimal places: " + amount.toPlainString(), e);
        }
    }

    /** Same as {@link #requireCents(BigDecimal, String)} and additionally rejects negative amounts. */
    public static BigDecimal requireNonNegativeCents(BigDecimal amount, String name) {
        BigDecimal cents = requireCents(amount, name);
        if (cents.signum() < 0) {
            throw new IllegalArgumentException(name + " must not be negative: " + cents.toPlainString());
        }
        return cents;
    }
}
