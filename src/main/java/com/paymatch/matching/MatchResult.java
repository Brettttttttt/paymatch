package com.paymatch.matching;

import java.util.UUID;

public record MatchResult(UUID matchId, MatchStatus status) {

	static MatchResult of(PaymentMatch match) {
		return new MatchResult(match.id(), match.status());
	}

}
