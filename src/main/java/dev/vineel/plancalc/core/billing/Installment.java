package dev.vineel.plancalc.core.billing;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * One scheduled payment.
 *
 * @param sequence 1-based position in the schedule
 * @param dueDate  date the payment is due
 * @param amount   amount due, in cents precision
 */
public record Installment(int sequence, LocalDate dueDate, BigDecimal amount) {

    public Installment {
        if (sequence < 1) {
            throw new IllegalArgumentException("sequence must start at 1");
        }
        Objects.requireNonNull(dueDate, "dueDate");
        Objects.requireNonNull(amount, "amount");
    }
}
