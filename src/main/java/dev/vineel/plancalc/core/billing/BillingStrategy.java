package dev.vineel.plancalc.core.billing;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Turns an annual premium into a payment schedule for one billing frequency.
 *
 * <p>Implementations only decide how many installments there are and when each one is due; the amounts come
 * from {@link InstallmentSplitter} so that every frequency follows the same remainder policy.
 */
public interface BillingStrategy {

    BillingFrequency frequency();

    /** Number of installments in one policy year. */
    int installmentCount();

    /**
     * Due date of the installment at {@code index} (0-based). Dates are always derived from the effective
     * date rather than from the previous installment, so month-end clamping never accumulates.
     */
    LocalDate dueDate(LocalDate effectiveDate, int index);

    /** Builds the schedule for one policy year starting on {@code effectiveDate}. */
    default InstallmentSchedule schedule(BigDecimal annualPremium, LocalDate effectiveDate) {
        Objects.requireNonNull(effectiveDate, "effectiveDate");
        List<BigDecimal> amounts = InstallmentSplitter.split(annualPremium, installmentCount());
        List<Installment> installments = new ArrayList<>(amounts.size());
        for (int i = 0; i < amounts.size(); i++) {
            installments.add(new Installment(i + 1, dueDate(effectiveDate, i), amounts.get(i)));
        }
        return new InstallmentSchedule(frequency(), installments);
    }
}
