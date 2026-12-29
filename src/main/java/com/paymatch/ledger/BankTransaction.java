package com.paymatch.ledger;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;

@Entity
public class BankTransaction {

	@Id
	private UUID id;

	private UUID workspaceId;

	private String description;

	private String reference;

	@Enumerated(EnumType.STRING)
	private Direction direction;

	private long amountMinor;

	private long allocatedMinor;

	private long explainedMinor;

	protected BankTransaction() {
	}

	public void allocate(long amount) {
		if (amount <= 0 || amount > leftMinor()) {
			throw new IllegalArgumentException("Cannot allocate " + amount + " from payment " + id);
		}
		allocatedMinor += amount;
	}

	public void release(long amount) {
		if (amount <= 0 || amount > allocatedMinor) {
			throw new IllegalArgumentException("Cannot release " + amount + " to payment " + id);
		}
		allocatedMinor -= amount;
	}

	/**
	 * Explains everything that is left.
	 * @return the amount explained
	 */
	public long explainRest() {
		long rest = leftMinor();
		if (rest == 0) {
			throw new IllegalStateException("Nothing is left to explain on payment " + id);
		}
		explainedMinor += rest;
		return rest;
	}

	public void removeExplanation() {
		explainedMinor = 0;
	}

	/** Money that is neither matched nor explained. Outgoing money can be neither. */
	public long leftMinor() {
		return direction == Direction.OUT ? 0 : amountMinor - allocatedMinor - explainedMinor;
	}

	public UUID id() {
		return id;
	}

	public String text() {
		return (description + " " + reference).strip();
	}

}
