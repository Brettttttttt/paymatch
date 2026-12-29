package com.paymatch.ledger;

import java.time.LocalDate;

/** The fingerprint and occurrence number together identify a bank row that has no ID of its own. */
public record NewBankTransaction(LocalDate bookedOn, String description, String reference, Direction direction,
		long amountMinor, String fingerprint, int occurrence) {
}
