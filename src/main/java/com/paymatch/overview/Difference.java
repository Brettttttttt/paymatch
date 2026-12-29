package com.paymatch.overview;

/** A stored amount that does not equal the sum of the records behind it. */
public record Difference(String record, long storedMinor, long recalculatedMinor) {
}
