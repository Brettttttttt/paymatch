package com.paymatch.ledger;

import java.time.LocalDate;

public record NewInvoice(String number, String customerName, LocalDate issueDate, LocalDate dueDate,
		long amountMinor) {
}
