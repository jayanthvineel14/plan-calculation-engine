package dev.vineel.plancalc.web;

/**
 * One invalid request field, listed in the {@code errors} property of a validation problem.
 *
 * @param field   JSON property name
 * @param message what is wrong with it
 */
public record FieldViolation(String field, String message) {
}
