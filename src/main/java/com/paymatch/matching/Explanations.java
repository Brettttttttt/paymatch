package com.paymatch.matching;

import java.util.Map;
import java.util.UUID;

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

/** Accounts for money that belongs to no invoice, such as a cash sale. */
@Service
public class Explanations {

	private final WorkspaceLock lock;

	private final MoneyExplanationRepository explanations;

	private final BankTransactionRepository payments;

	private final MatchFinder finder;

	private final AuditLog audit;

	Explanations(WorkspaceLock lock, MoneyExplanationRepository explanations, BankTransactionRepository payments,
			MatchFinder finder, AuditLog audit) {
		this.lock = lock;
		this.explanations = explanations;
		this.payments = payments;
		this.finder = finder;
		this.audit = audit;
	}

	/** Covers everything left on the payment, never part of it. */
	@Transactional
	public UUID explain(Actor actor, UUID paymentId, ExplanationCategory category, String note) {
		if (category == null) {
			throw new InvalidRequestException("Choose a category");
		}
		String cleanNote = Note.require(note, "A note");
		lock.acquire(actor.workspaceId());
		BankTransaction payment = payments.findByWorkspaceIdAndId(actor.workspaceId(), paymentId)
			.orElseThrow(() -> new NotFoundException("Payment not found"));
		if (payment.leftMinor() == 0) {
			throw new ConflictException("This payment has no unexplained money");
		}
		MoneyExplanation explanation = explanations.save(new MoneyExplanation(actor, payment, category, cleanNote));
		finish(actor, AuditAction.MONEY_EXPLAINED, explanation);
		return explanation.id();
	}

	/** Makes the money unexplained again. */
	@Transactional
	public void reverse(Actor actor, UUID explanationId) {
		lock.acquire(actor.workspaceId());
		MoneyExplanation explanation = explanations.findByWorkspaceIdAndId(actor.workspaceId(), explanationId)
			.orElseThrow(() -> new NotFoundException("Explanation not found"));
		if (!explanation.isReversed()) {
			explanation.reverse(actor);
			finish(actor, AuditAction.EXPLANATION_REVERSED, explanation);
		}
	}

	private void finish(Actor actor, AuditAction action, MoneyExplanation explanation) {
		audit.record(actor, action, explanation.id(),
				Map.of("payment", explanation.payment().text(), "category", explanation.category().name(), "note",
						explanation.note(), "amountMinor", explanation.amountMinor()));
		explanations.flush();
		finder.findMatches(actor);
	}

}
