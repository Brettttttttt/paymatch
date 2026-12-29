package com.paymatch.matching;

import java.util.Map;
import java.util.UUID;

/**
 * A match chosen by a person.
 * @param requestId created once by the browser, so that a double click makes one match
 * @param amounts how much goes to each invoice, by invoice ID
 */
public record ManualMatch(UUID requestId, UUID paymentId, Map<UUID, Long> amounts) {
}
