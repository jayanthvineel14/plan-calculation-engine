package dev.vineel.plancalc.core.rating;

/** Thrown when no rate applies to a request, for example an effective date before the first rate table. */
public class RateUnavailableException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public RateUnavailableException(String message) {
        super(message);
    }
}
