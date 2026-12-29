package com.paymatch.imports;

/** A problem on one row, numbered as a spreadsheet shows it: the header is row 1. */
public record RowError(int row, String message) {
}
