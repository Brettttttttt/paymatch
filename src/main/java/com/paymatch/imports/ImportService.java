package com.paymatch.imports;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paymatch.audit.AuditAction;
import com.paymatch.audit.AuditLog;
import com.paymatch.error.ConflictException;
import com.paymatch.identity.Actor;
import com.paymatch.identity.WorkspaceLock;
import com.paymatch.imports.ImportResult.SkippedRow;
import com.paymatch.ledger.LedgerImports;
import com.paymatch.ledger.NewBankTransaction;
import com.paymatch.ledger.NewInvoice;
import com.paymatch.matching.ImportedDecisions;
import com.paymatch.matching.MatchFinder;

/** Each import either succeeds as a whole or changes nothing. */
@Service
public class ImportService {

	private final WorkspaceLock lock;

	private final ImportBatches batches;

	private final LedgerImports ledger;

	private final ImportedDecisions decisions;

	private final MatchFinder matches;

	private final AuditLog audit;

	ImportService(WorkspaceLock lock, ImportBatches batches, LedgerImports ledger, ImportedDecisions decisions,
			MatchFinder matches, AuditLog audit) {
		this.lock = lock;
		this.batches = batches;
		this.ledger = ledger;
		this.decisions = decisions;
		this.matches = matches;
		this.audit = audit;
	}

	@Transactional
	public ImportResult importInvoices(Actor actor, String uploadName, byte[] content) {
		String filename = ImportBatches.cleanFilename(uploadName);
		List<ParsedRow<NewInvoice>> rows = InvoiceCsv.read(content);
		lock.acquire(actor.workspaceId());

		Map<String, NewInvoice> existing = ledger.findInvoices(actor.workspaceId(),
				rows.stream().map(row -> row.value().number()).toList());
		List<NewInvoice> added = new ArrayList<>();
		List<SkippedRow> skipped = new ArrayList<>();
		List<RowError> errors = new ArrayList<>();
		for (ParsedRow<NewInvoice> row : rows) {
			NewInvoice invoice = row.value();
			NewInvoice saved = existing.get(invoice.number());
			if (saved == null) {
				added.add(invoice);
			}
			else if (saved.equals(invoice)) {
				skipped.add(new SkippedRow(row.row(), invoice.number()));
			}
			else {
				errors.add(new RowError(row.row(), invoice.number() + " already exists with different details"));
			}
		}
		CsvFile.rejectIfAny(errors);

		UUID importId = batches.start(actor, "INVOICES", filename);
		ledger.addInvoices(actor.workspaceId(), importId, added);
		return finish(actor, importId, filename, added.size(), skipped);
	}

	@Transactional
	public ImportResult importBankTransactions(Actor actor, String uploadName, byte[] content) {
		String filename = ImportBatches.cleanFilename(uploadName);
		List<ParsedRow<NewBankTransaction>> rows = BankCsv.read(content);
		lock.acquire(actor.workspaceId());

		UUID importId = batches.start(actor, "BANK_TRANSACTIONS", filename);
		boolean[] added = ledger.addBankTransactions(actor.workspaceId(), importId,
				rows.stream().map(ParsedRow::value).toList());
		List<SkippedRow> skipped = new ArrayList<>();
		for (int i = 0; i < added.length; i++) {
			if (!added[i]) {
				NewBankTransaction transaction = rows.get(i).value();
				skipped.add(new SkippedRow(rows.get(i).row(),
						(transaction.bookedOn() + " " + transaction.description() + " " + transaction.reference())
							.strip()));
			}
		}
		return finish(actor, importId, filename, rows.size() - skipped.size(), skipped);
	}

	/** Deletes the imported rows, so that a corrected file does not look like a duplicate. */
	@Transactional
	public void undo(Actor actor, UUID importId) {
		lock.acquire(actor.workspaceId());
		ImportBatches.Batch batch = batches.find(actor, importId);
		if (batch.undone()) {
			throw new ConflictException("This import was already undone");
		}
		if (decisions.anyActive(actor.workspaceId(), importId)) {
			throw new ConflictException("Reverse the confirmed matches and explanations that use this import first");
		}
		decisions.deleteInactive(actor.workspaceId(), importId);
		ledger.deleteImported(actor.workspaceId(), importId);
		batches.markUndone(actor, importId);
		audit.record(actor, AuditAction.IMPORT_UNDONE, importId, Map.of("filename", batch.filename()));
	}

	private ImportResult finish(Actor actor, UUID importId, String filename, int added, List<SkippedRow> skipped) {
		batches.finish(importId, added, skipped.size());
		audit.record(actor, AuditAction.IMPORT_ADDED, importId,
				Map.of("filename", filename, "rowsAdded", added, "rowsSkipped", skipped.size()));
		matches.findMatches(actor);
		return new ImportResult(importId, added, List.copyOf(skipped));
	}

}
