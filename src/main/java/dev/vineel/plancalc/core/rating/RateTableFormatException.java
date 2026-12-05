package dev.vineel.plancalc.core.rating;

/** The rate table document is not valid. The message names the offending location. */
public class RateTableFormatException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public RateTableFormatException(String message) {
        super(message);
    }

    public RateTableFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}
