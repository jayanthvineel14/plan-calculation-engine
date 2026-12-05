package dev.vineel.plancalc.core.eligibility;

/** How an eligibility finding affects the quote. */
public enum Severity {
    /** The applicant cannot be quoted. */
    FAILURE,
    /** The applicant can be quoted, but an extra underwriting step is required. */
    FLAG
}
