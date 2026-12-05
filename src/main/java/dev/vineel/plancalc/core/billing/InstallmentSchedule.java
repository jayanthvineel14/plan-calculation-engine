package dev.vineel.plancalc.core.billing;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Payment plan for one policy year.
 *
 * @param frequency    billing frequency the schedule was built for
 * @param installments payments in due-date order
 */
public record InstallmentSchedule(BillingFrequency frequency, List<Installment> installments) {

    public InstallmentSchedule {
        Objects.requireNonNull(frequency, "frequency");
        installments = List.copyOf(Objects.requireNonNull(installments, "installments"));
        if (installments.isEmpty()) {
            throw new IllegalArgumentException("A schedule needs at least one installment");
        }
    }

    public int count() {
        return installments.size();
    }

    /** Sum of all installments; equals the annual premium the schedule was built from. */
    public BigDecimal total() {
        return installments.stream().map(Installment::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
