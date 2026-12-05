package dev.vineel.plancalc.core.billing;

/** Index validation shared by the billing strategies. */
final class InstallmentIndex {

    private InstallmentIndex() {
    }

    static void check(int index, int count) {
        if (index < 0 || index >= count) {
            throw new IllegalArgumentException("Installment index " + index + " is outside 0.." + (count - 1));
        }
    }
}
