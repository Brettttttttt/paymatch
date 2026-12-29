package com.paymatch.matching;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.paymatch.identity.Actor;
import com.paymatch.ledger.BankTransaction;
import com.paymatch.ledger.Invoice;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;

/** One payment and the invoices it pays. The totals change only through this class. */
@Entity
class PaymentMatch {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private UUID id;

	private UUID workspaceId;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "bank_transaction_id")
	private BankTransaction payment;

	@OneToMany(mappedBy = "match", cascade = CascadeType.PERSIST)
	private List<MatchAllocation> allocations = new ArrayList<>();

	@Enumerated(EnumType.STRING)
	private MatchStatus status;

	@Enumerated(EnumType.STRING)
	private MatchMethod method;

	private String reason;

	private UUID requestId;

	private UUID decidedBy;

	private Instant decidedAt;

	protected PaymentMatch() {
	}

	static PaymentMatch manual(Actor actor, UUID requestId, BankTransaction payment, Map<Invoice, Long> amounts) {
		PaymentMatch match = new PaymentMatch();
		match.workspaceId = actor.workspaceId();
		match.requestId = requestId;
		match.payment = payment;
		match.status = MatchStatus.SUGGESTED;
		match.method = MatchMethod.MANUAL;
		match.reason = "Matched by hand";
		amounts.forEach((invoice, amount) -> match.allocations
			.add(new MatchAllocation(actor.workspaceId(), match, invoice, amount)));
		return match;
	}

	/** Whether the payment has enough left, and every invoice still owes enough. */
	boolean fits() {
		return totalMinor() <= payment.leftMinor()
				&& allocations.stream().allMatch(part -> part.amountMinor() <= part.invoice().owedMinor());
	}

	void confirm(Actor actor) {
		requireStatus(MatchStatus.SUGGESTED);
		payment.allocate(totalMinor());
		allocations.forEach(part -> part.invoice().allocate(part.amountMinor()));
		decide(MatchStatus.CONFIRMED, actor);
	}

	void reject(Actor actor) {
		requireStatus(MatchStatus.SUGGESTED);
		decide(MatchStatus.REJECTED, actor);
	}

	void reverse(Actor actor) {
		requireStatus(MatchStatus.CONFIRMED);
		payment.release(totalMinor());
		allocations.forEach(part -> part.invoice().release(part.amountMinor()));
		decide(MatchStatus.REVERSED, actor);
	}

	private void requireStatus(MatchStatus expected) {
		if (status != expected) {
			throw new IllegalStateException("Match " + id + " is " + status + ", not " + expected);
		}
	}

	private void decide(MatchStatus newStatus, Actor actor) {
		status = newStatus;
		decidedBy = actor.userId();
		decidedAt = Instant.now();
	}

	private long totalMinor() {
		return allocations.stream().mapToLong(MatchAllocation::amountMinor).sum();
	}

	UUID id() {
		return id;
	}

	MatchStatus status() {
		return status;
	}

	BankTransaction payment() {
		return payment;
	}

	Map<UUID, Long> amountsByInvoice() {
		return allocations.stream()
			.collect(Collectors.toMap(part -> part.invoice().id(), MatchAllocation::amountMinor));
	}

	/** Readable without the original rows, because undoing an import can delete them. */
	Map<String, Object> auditDetails() {
		return Map.of("method", method.name(), "payment", payment.text(), "invoices",
				allocations.stream()
					.collect(Collectors.toMap(part -> part.invoice().number(), MatchAllocation::amountMinor)));
	}

}
