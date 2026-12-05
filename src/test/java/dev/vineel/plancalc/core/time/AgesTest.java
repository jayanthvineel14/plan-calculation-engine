package dev.vineel.plancalc.core.time;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AgesTest {

    @ParameterizedTest(name = "born {0}, age on {1} is {2}")
    @CsvSource({
            "2000-06-15, 2026-06-14, 25",
            "2000-06-15, 2026-06-15, 26",
            "2000-02-29, 2027-02-28, 26",
            "2000-02-29, 2027-03-01, 27",
            "2000-02-29, 2028-02-28, 27",
            "2000-02-29, 2028-02-29, 28",
            "2000-01-01, 2000-01-01, 0",
            "2000-12-31, 2001-12-30, 0",
            "2000-12-31, 2001-12-31, 1"
    })
    void countsCompletedYears(LocalDate dateOfBirth, LocalDate onDate, int expected) {
        assertEquals(expected, Ages.ageOn(dateOfBirth, onDate));
    }

    @Test
    void dateBeforeBirthCountsAsZero() {
        assertEquals(0, Ages.ageOn(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 2, 1)));
        assertEquals(0, Ages.ageOn(LocalDate.of(2030, 3, 1), LocalDate.of(2026, 2, 1)));
    }

    @Test
    void rejectsMissingDates() {
        assertThrows(NullPointerException.class, () -> Ages.ageOn(null, LocalDate.of(2026, 1, 1)));
        assertThrows(NullPointerException.class, () -> Ages.ageOn(LocalDate.of(2000, 1, 1), null));
    }
}
