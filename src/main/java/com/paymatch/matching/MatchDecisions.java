package com.paymatch.matching;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paymatch.audit.AuditAction;
import com.paymatch.audit.AuditLog;
import com.paymatch.error.ConflictException;
import com.paymatch.error.InvalidRequestException;
import com.paymatch.error.NotFoundException;
import com.paymatch.identity.Actor;
import com.paymatch.identity.WorkspaceLock;
import com.paymatch.ledger.BankTransaction;
import com.paymatch.ledger.BankTransactionRepository;
import com.paymatch.ledger.Invoice;
import com.paymatch.ledger.InvoiceRepository;

/**
 * Confirms, rejects, and reverses matches. Every method locks the workspace before reading anything, so it
 * decides on current amounts. Repeating a decision returns the same result and changes nothing.
 */
@Service
public class MatchDecisions {

	private final WorkspaceLock lock;

	private final PaymentMatchRepository matches;

	private final BankTransactionRepository payments;

	private final InvoiceRepository invoices;

	private final MatchFinder finder;

	private final AuditLog audit;

	MatchDecisions(WorkspaceLock lock, PaymentMatchRepository matches, BankTransactionRepository payments,
			InvoiceRepository invoices, MatchFinder finder, AuditLog audit) {
		this.lock = lock;
		this.matches = matches;
		this.payments = payments;
		this.invoices = invoices;
		this.finder = finder;
		this.audit = audit;
	}

	@Transactional
	public MatchResult confirm(Actor actor, UUID matchId) {
		PaymentMatch match = lockAndFind(actor, matchId);
		if (match.status() != MatchStatus.CONFIRMED) {
			requireSuggested(match);
			confirm(actor, match);
			refreshSuggestions(actor);
		}
		return MatchResult.of(match);
	}

	@Transactional
	public MatchResult reject(Actor actor, UUID matchId) {
		PaymentMatch match = lockAndFind(actor, matchId);
		if (match.status() != MatchStatus.REJECTED) {
			requireSuggested(match);
			match.reject(actor);
			audit.record(actor, AuditAction.MATCH_REJECTED, match.id(), match.auditDetails());
			refreshSuggestions(actor);
		}
		return MatchResult.of(match);
	}

	@Transactional
	public MatchResult reverse(Actor actor, UUID matchId) {
		PaymentMatch match = lockAndFind(actor, matchId);
		if (match.status() != MatchStatus.REVERSED) {
			if (match.status() != MatchStatus.CONFIRMED) {
				throw new ConflictException("Only a confirmed match can be reversed");
			}
			match.reverse(actor);
			audit.record(actor, AuditAction.MATCH_REVERSED, match.id(), match.auditDetails());
			refreshSuggestions(actor);
		}
		return MatchResult.of(match);
	}

	@Transactional
	public MatchResult matchByHand(Actor actor, ManualMatch request) {
		requireComplete(request);
		lock.acquire(actor.workspaceId());
		PaymentMatch earlier = matches.findByWorkspaceIdAndRequestId(actor.workspaceId(), request.requestId())
			.orElse(null);
		if (earlier != null) {
			if (!earlier.payment().id().equals(request.paymentId())
					|| !earlier.amountsByInvoice().equals(request.amounts())) {
				throw new ConflictException("This request ID was already used for a different match");
			}
			return MatchResult.of(earlier);
		}

		BankTransaction payment = payments.findByWorkspaceIdAndId(actor.workspaceId(), request.paymentId())
			.orElseThrow(() -> new NotFoundException("Payment not found"));
		List<Invoice> chosen = invoices.findByWorkspaceIdAndIdIn(actor.workspaceId(), request.amounts().keySet());
		if (chosen.size() != request.amounts().size()) {
			throw new NotFoundException("Invoice not found");
		}
		PaymentMatch match = PaymentMatch.manual(actor, request.requestId(), payment,
				chosen.stream().collect(Collectors.toMap(Function.identity(), i -> request.amounts().get(i.id()))));
		requireFits(match);
		match.confirm(actor);
		PaymentMatch saved = matches.save(match);
		audit.record(actor, AuditAction.MATCH_CONFIRMED, saved.id(), saved.auditDetails());
		refreshSuggestions(actor);
		return MatchResult.of(saved);
	}

	/**
	 * Confirms every strong suggestion that still fits. If two want the same money, the first one gets it.
	 * @return how many were confirmed
	 */
	@Transactional
	public int confirmStrong(Actor actor) {
		lock.acquire(actor.workspaceId());
		int confirmed = 0;
		List<UUID> ids = matches.findStrongSuggestionIds(actor.workspaceId());
		for (PaymentMatch match : matches.findWithDetails(actor.workspaceId(), ids)) {
			if (match.fits()) {
				confirm(actor, match);
				confirmed++;
			}
		}
		refreshSuggestions(actor);
		return confirmed;
	}

	private PaymentMatch lockAndFind(Actor actor, UUID matchId) {
		lock.acquire(actor.workspaceId());
		return matches.findByWorkspaceIdAndId(actor.workspaceId(), matchId)
			.orElseThrow(() -> new NotFoundException("Match not found"));
	}

	private void confirm(Actor actor, PaymentMatch match) {
		requireFits(match);
		match.confirm(actor);
		audit.record(actor, AuditAction.MATCH_CONFIRMED, match.id(), match.auditDetails());
	}

	/** The finder reads with plain SQL, so Hibernate's changes must reach the database first. */
	private void refreshSuggestions(Actor actor) {
		matches.flush();
		finder.findMatches(actor);
	}

	private static void requireSuggested(PaymentMatch match) {
		if (match.status() != MatchStatus.SUGGESTED) {
			throw new ConflictException("This suggestion is no longer open");
		}
	}

	private static void requireFits(PaymentMatch match) {
		if (!match.fits()) {
			throw new ConflictException("The amount is more than the payment has left or an invoice still owes");
		}
	}

	private static void requireComplete(ManualMatch request) {
		if (request.requestId() == null || request.paymentId() == null || request.amounts() == null
				|| request.amounts().isEmpty()) {
			throw new InvalidRequestException("Choose a payment and at least one invoice");
		}
		for (Map.Entry<UUID, Long> part : request.amounts().entrySet()) {
			if (part.getKey() == null || part.getValue() == null || part.getValue() <= 0) {
				throw new InvalidRequestException("Every invoice needs an amount above zero");
			}
		}
	}

}
