package com.paymatch.matching;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * One possible match.
 * @param allocations how much of the payment goes to each invoice
 */
record Suggestion(UUID paymentId, int rule, Confidence confidence, String reason, Map<UUID, Long> allocations) {

	Combination combination() {
		return new Combination(paymentId, allocations.keySet());
	}

	/** A payment and the invoices it might pay. Once rejected, it is not suggested again. */
	record Combination(UUID paymentId, Set<UUID> invoiceIds) {
	}

}
