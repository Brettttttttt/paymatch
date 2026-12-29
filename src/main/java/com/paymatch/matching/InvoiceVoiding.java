package com.paymatch.matching;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paymatch.audit.AuditAction;
import com.paymatch.audit.AuditLog;
import com.paymatch.error.ConflictException;
import com.paymatch.error.NotFoundException;
import com.paymatch.identity.Actor;
import com.paymatch.identity.WorkspaceLock;
import com.paymatch.ledger.Invoice;
import com.paymatch.ledger.InvoiceRepository;

/** Cancels a wrong invoice, so that a corrected one can use its number. */
@Service
public class InvoiceVoiding {

	private final WorkspaceLock lock;

	private final InvoiceRepository invoices;

	private final MatchFinder finder;

	private final AuditLog audit;

	InvoiceVoiding(WorkspaceLock lock, InvoiceRepository invoices, MatchFinder finder, AuditLog audit) {
		this.lock = lock;
		this.invoices = invoices;
		this.finder = finder;
		this.audit = audit;
	}

	@Transactional
	public void voidInvoice(Actor actor, UUID invoiceId, String reason) {
		String cleanReason = Note.require(reason, "A reason");
		lock.acquire(actor.workspaceId());
		Invoice invoice = invoices.findByWorkspaceIdAndId(actor.workspaceId(), invoiceId)
			.orElseThrow(() -> new NotFoundException("Invoice not found"));
		if (invoice.isVoided()) {
			throw new ConflictException("This invoice is already voided");
		}
		if (invoice.allocatedMinor() > 0) {
			throw new ConflictException("Reverse the matches on this invoice first");
		}
		invoice.markVoid(cleanReason, Instant.now());
		invoices.flush();
		audit.record(actor, AuditAction.INVOICE_VOIDED, invoice.id(),
				Map.of("invoice", invoice.number(), "reason", cleanReason));
		finder.findMatches(actor);
	}

}
