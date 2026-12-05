package dev.vineel.plancalc.core.rating;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Annual rate per 1,000 of coverage for an inclusive age range.
 *
 * @param minAge          youngest age in the band
 * @param maxAge          oldest age in the band
 * @param ratePerThousand annual premium per 1,000 of coverage
 */
public record AgeBand(int minAge, int maxAge, BigDecimal ratePerThousand) {

    public AgeBand {
        if (minAge < 0 || maxAge < minAge) {
            throw new IllegalArgumentException("Invalid age band " + minAge + ".." + maxAge);
        }
        Objects.requireNonNull(ratePerThousand, "ratePerThousand");
        if (ratePerThousand.signum() <= 0) {
            throw new IllegalArgumentException("Rate for ages " + minAge + ".." + maxAge + " must be positive");
        }
    }

    public boolean contains(int age) {
        return age >= minAge && age <= maxAge;
    }
}
