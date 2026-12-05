package dev.vineel.plancalc.web.dto;

import dev.vineel.plancalc.core.billing.Installment;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One scheduled payment.
 *
 * @param sequence 1-based position
 * @param dueDate  due date
 * @param amount   amount due
 */
public record InstallmentView(int sequence, LocalDate dueDate, BigDecimal amount) {

    static InstallmentView from(Installment installment) {
        return new InstallmentView(installment.sequence(), installment.dueDate(), installment.amount());
    }
}
