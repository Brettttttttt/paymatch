package com.paymatch.ledger;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Invoice {

	@Id
	private UUID id;

	private UUID workspaceId;

	private String invoiceNumber;

	private long amountMinor;

	private long allocatedMinor;

	private Instant voidedAt;

	private String voidReason;

	protected Invoice() {
	}

	public void allocate(long amount) {
		if (amount <= 0 || amount > owedMinor()) {
			throw new IllegalArgumentException("Cannot allocate " + amount + " to invoice " + id);
		}
		allocatedMinor += amount;
	}

	public void release(long amount) {
		if (amount <= 0 || amount > allocatedMinor) {
			throw new IllegalArgumentException("Cannot release " + amount + " from invoice " + id);
		}
		allocatedMinor -= amount;
	}

	public void markVoid(String reason, Instant when) {
		if (isVoided() || allocatedMinor > 0) {
			throw new IllegalStateException("Cannot void invoice " + id);
		}
		voidReason = reason;
		voidedAt = when;
	}

	public boolean isVoided() {
		return voidedAt != null;
	}

	/** Nothing is owed on a voided invoice. */
	public long owedMinor() {
		return isVoided() ? 0 : amountMinor - allocatedMinor;
	}

	public long allocatedMinor() {
		return allocatedMinor;
	}

	public UUID id() {
		return id;
	}

	public String number() {
		return invoiceNumber;
	}

}
