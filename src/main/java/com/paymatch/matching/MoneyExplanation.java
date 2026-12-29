package com.paymatch.matching;

import java.time.Instant;
import java.util.UUID;

import com.paymatch.identity.Actor;
import com.paymatch.ledger.BankTransaction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/** Why the rest of a payment belongs to no invoice. */
@Entity
class MoneyExplanation {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private UUID id;

	private UUID workspaceId;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "bank_transaction_id")
	private BankTransaction payment;

	@Enumerated(EnumType.STRING)
	private ExplanationCategory category;

	private String note;

	private long amountMinor;

	private UUID createdBy;

	@Column(updatable = false)
	private Instant createdAt;

	private UUID reversedBy;

	private Instant reversedAt;

	protected MoneyExplanation() {
	}

	MoneyExplanation(Actor actor, BankTransaction payment, ExplanationCategory category, String note) {
		this.workspaceId = actor.workspaceId();
		this.payment = payment;
		this.category = category;
		this.note = note;
		this.amountMinor = payment.explainRest();
		this.createdBy = actor.userId();
		this.createdAt = Instant.now();
	}

	void reverse(Actor actor) {
		payment.removeExplanation();
		reversedBy = actor.userId();
		reversedAt = Instant.now();
	}

	boolean isReversed() {
		return reversedAt != null;
	}

	UUID id() {
		return id;
	}

	BankTransaction payment() {
		return payment;
	}

	ExplanationCategory category() {
		return category;
	}

	String note() {
		return note;
	}

	long amountMinor() {
		return amountMinor;
	}

}
