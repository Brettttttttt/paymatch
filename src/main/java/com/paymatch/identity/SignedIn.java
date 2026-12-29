package com.paymatch.identity;

import java.time.Instant;

/**
 * Who is using the current session.
 * @param expiresAt when a demo ends, or null for an account
 */
public record SignedIn(Actor actor, String workspaceName, boolean demo, Instant expiresAt) {

	public boolean hasExpired(Instant now) {
		return expiresAt != null && !now.isBefore(expiresAt);
	}

}
