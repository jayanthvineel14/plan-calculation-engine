package dev.vineel.plancalc.core.quote;

/** The coverage change request is inconsistent with the policy, for example a change date outside the term. */
public class InvalidCoverageChangeException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidCoverageChangeException(String message) {
        super(message);
    }
}
