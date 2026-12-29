package com.paymatch.overview;

/** Received always equals matched + explained + unexplained. */
public record Totals(long receivedMinor, long matchedMinor, long explainedMinor, long unexplainedMinor,
		long owedMinor) {
}
