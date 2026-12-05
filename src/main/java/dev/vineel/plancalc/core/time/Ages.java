package dev.vineel.plancalc.core.time;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/** Age calculation used for eligibility and rating. */
public final class Ages {

    private Ages() {
    }

    /**
     * Returns the age in completed years on {@code onDate}.
     *
     * <p>A person born on 29 February gains a year on 1 March in non-leap years, which is how
     * {@code java.time} counts whole years. If {@code onDate} is before the date of birth the result is
     * zero, so the caller's minimum-age rule reports it instead of a negative number.
     */
    public static int ageOn(LocalDate dateOfBirth, LocalDate onDate) {
        Objects.requireNonNull(dateOfBirth, "dateOfBirth");
        Objects.requireNonNull(onDate, "onDate");
        if (onDate.isBefore(dateOfBirth)) {
            return 0;
        }
        return Math.toIntExact(ChronoUnit.YEARS.between(dateOfBirth, onDate));
    }
}
