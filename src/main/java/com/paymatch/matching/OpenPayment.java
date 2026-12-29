package com.paymatch.matching;

import java.time.LocalDate;
import java.util.UUID;

/** Incoming money that is not fully matched or explained yet. */
record OpenPayment(UUID id, LocalDate bookedOn, String description, String reference, long leftMinor) {

	String text() {
		return description + " " + reference;
	}

}
