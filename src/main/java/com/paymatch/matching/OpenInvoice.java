package com.paymatch.matching;

import java.time.LocalDate;
import java.util.UUID;

/** An invoice that still has money owed on it. */
record OpenInvoice(UUID id, String number, String customerName, LocalDate issueDate, LocalDate dueDate,
		long owedMinor) {
}
