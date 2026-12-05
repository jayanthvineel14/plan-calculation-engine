package dev.vineel.plancalc.core.rating;

import dev.vineel.plancalc.core.plan.PlanCode;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Reads the rate table document ({@code rates/rate-tables.json}).
 *
 * <pre>
 * {
 *   "currency": "CAD",
 *   "versions": [
 *     {
 *       "effectiveFrom": "2025-07-01",
 *       "termFactors": { "1": 1.00, "3": 1.04 },
 *       "plans": {
 *         "STANDARD": [ { "minAge": 18, "maxAge": 29, "ratePerThousand": 0.9475 } ]
 *       }
 *     }
 *   ]
 * }
 * </pre>
 *
 * Unknown keys are rejected so that a typo cannot silently drop a value. Rates may have at most four decimal
 * places and term factors at most two; both are normalised to that scale.
 */
public final class RateTableReader {

    /** Decimal places allowed in {@code ratePerThousand}. */
    public static final int RATE_SCALE = 4;

    /** Decimal places allowed in term factors. */
    public static final int TERM_FACTOR_SCALE = 2;

    private RateTableReader() {
    }

    public static RateTableSet read(InputStream in) throws IOException {
        Objects.requireNonNull(in, "in");
        return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
    }

    public static RateTableSet parse(String json) {
        Objects.requireNonNull(json, "json");
        Map<String, Object> root = object(StrictJsonParser.parse(json), "$");
        allowOnly(root, "$", Set.of("description", "currency", "versions"));
        String currency = string(root.get("currency"), "$.currency");
        List<Object> versions = array(root.get("versions"), "$.versions");
        List<RateTable> tables = new ArrayList<>();
        for (int i = 0; i < versions.size(); i++) {
            tables.add(version(versions.get(i), "$.versions[" + i + "]"));
        }
        try {
            return new RateTableSet(currency, tables);
        } catch (IllegalArgumentException e) {
            throw new RateTableFormatException("$.versions: " + e.getMessage(), e);
        }
    }

    private static RateTable version(Object node, String path) {
        Map<String, Object> version = object(node, path);
        allowOnly(version, path, Set.of("effectiveFrom", "termFactors", "plans"));
        LocalDate effectiveFrom = date(version.get("effectiveFrom"), path + ".effectiveFrom");

        Map<String, Object> factorNodes = object(version.get("termFactors"), path + ".termFactors");
        Map<Integer, BigDecimal> termFactors = new LinkedHashMap<>();
        factorNodes.forEach((key, value) -> {
            String factorPath = path + ".termFactors." + key;
            termFactors.put(positiveInt(key, factorPath), decimal(value, factorPath, TERM_FACTOR_SCALE));
        });

        Map<String, Object> planNodes = object(version.get("plans"), path + ".plans");
        Map<PlanCode, List<AgeBand>> bands = new EnumMap<>(PlanCode.class);
        planNodes.forEach((key, value) -> {
            String planPath = path + ".plans." + key;
            bands.put(planCode(key, planPath), bands(value, planPath));
        });

        try {
            return new RateTable(effectiveFrom, termFactors, bands);
        } catch (IllegalArgumentException e) {
            throw new RateTableFormatException(path + ": " + e.getMessage(), e);
        }
    }

    private static List<AgeBand> bands(Object node, String path) {
        List<Object> items = array(node, path);
        List<AgeBand> bands = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
            String bandPath = path + "[" + i + "]";
            Map<String, Object> band = object(items.get(i), bandPath);
            allowOnly(band, bandPath, Set.of("minAge", "maxAge", "ratePerThousand"));
            int minAge = integer(band.get("minAge"), bandPath + ".minAge");
            int maxAge = integer(band.get("maxAge"), bandPath + ".maxAge");
            BigDecimal rate = decimal(band.get("ratePerThousand"), bandPath + ".ratePerThousand", RATE_SCALE);
            try {
                bands.add(new AgeBand(minAge, maxAge, rate));
            } catch (IllegalArgumentException e) {
                throw new RateTableFormatException(bandPath + ": " + e.getMessage(), e);
            }
        }
        return bands;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> object(Object node, String path) {
        if (node instanceof Map<?, ?>) {
            return (Map<String, Object>) node;
        }
        throw new RateTableFormatException(path + " must be an object");
    }

    @SuppressWarnings("unchecked")
    private static List<Object> array(Object node, String path) {
        if (node instanceof List<?>) {
            return (List<Object>) node;
        }
        throw new RateTableFormatException(path + " must be an array");
    }

    private static String string(Object node, String path) {
        if (node instanceof String s && !s.isBlank()) {
            return s;
        }
        throw new RateTableFormatException(path + " must be a non-blank string");
    }

    private static LocalDate date(Object node, String path) {
        String text = string(node, path);
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new RateTableFormatException(path + " must be an ISO date (yyyy-MM-dd): " + text, e);
        }
    }

    private static int integer(Object node, String path) {
        if (node instanceof BigDecimal number) {
            try {
                return number.intValueExact();
            } catch (ArithmeticException e) {
                throw new RateTableFormatException(path + " must be a whole number: " + number.toPlainString(), e);
            }
        }
        throw new RateTableFormatException(path + " must be a number");
    }

    private static BigDecimal decimal(Object node, String path, int maxScale) {
        if (!(node instanceof BigDecimal number)) {
            throw new RateTableFormatException(path + " must be a number");
        }
        try {
            return number.setScale(maxScale, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new RateTableFormatException(
                    path + " must not have more than " + maxScale + " decimal places: " + number.toPlainString(), e);
        }
    }

    private static int positiveInt(String text, String path) {
        if (text.matches("[1-9][0-9]{0,2}")) {
            return Integer.parseInt(text);
        }
        throw new RateTableFormatException(path + ": term must be a positive whole number of years");
    }

    private static PlanCode planCode(String text, String path) {
        try {
            return PlanCode.valueOf(text);
        } catch (IllegalArgumentException e) {
            throw new RateTableFormatException(path + ": unknown plan code", e);
        }
    }

    private static void allowOnly(Map<String, Object> object, String path, Set<String> allowed) {
        for (String key : object.keySet()) {
            if (!allowed.contains(key)) {
                throw new RateTableFormatException(path + " has an unknown key \"" + key + "\"");
            }
        }
    }
}
