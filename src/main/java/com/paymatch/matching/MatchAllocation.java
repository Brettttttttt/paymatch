package com.paymatch.matching;

import java.util.UUID;

import com.paymatch.ledger.Invoice;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/** The part of a payment that goes to one invoice. */
@Entity
class MatchAllocation {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private UUID id;

	private UUID workspaceId;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "payment_match_id")
	private PaymentMatch match;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "invoice_id")
	private Invoice invoice;

	private long amountMinor;

	protected MatchAllocation() {
	}

	MatchAllocation(UUID workspaceId, PaymentMatch match, Invoice invoice, long amountMinor) {
		this.workspaceId = workspaceId;
		this.match = match;
		this.invoice = invoice;
		this.amountMinor = amountMinor;
	}

	Invoice invoice() {
		return invoice;
	}

	long amountMinor() {
		return amountMinor;
	}

}
