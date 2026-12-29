package com.paymatch.ledger;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Adds and removes many ledger rows at once. */
@Repository
public class LedgerImports {

	private final JdbcTemplate batch;

	private final JdbcClient jdbc;

	LedgerImports(JdbcTemplate batch, JdbcClient jdbc) {
		this.batch = batch;
		this.jdbc = jdbc;
	}

	/** Voided invoices are left out, because their numbers can be used again. */
	public Map<String, NewInvoice> findInvoices(UUID workspaceId, Collection<String> numbers) {
		return jdbc.sql("""
				SELECT invoice_number AS number, customer_name, issue_date, due_date, amount_minor
				FROM invoice
				WHERE workspace_id = :workspace AND voided_at IS NULL AND invoice_number = ANY(:numbers)""")
			.param("workspace", workspaceId)
			.param("numbers", numbers.toArray(String[]::new))
			.query(NewInvoice.class)
			.stream()
			.collect(Collectors.toMap(NewInvoice::number, Function.identity()));
	}

	public void addInvoices(UUID workspaceId, UUID importId, List<NewInvoice> invoices) {
		batch.batchUpdate("""
				INSERT INTO invoice (workspace_id, import_batch_id, invoice_number, customer_name,
				                     issue_date, due_date, amount_minor)
				VALUES (?, ?, ?, ?, ?, ?, ?)""",
				invoices.stream()
					.map(invoice -> new Object[] { workspaceId, importId, invoice.number(), invoice.customerName(),
							invoice.issueDate(), invoice.dueDate(), invoice.amountMinor() })
					.toList());
	}

	/**
	 * Lets the unique constraint decide which rows are new, so a repeated import is always safe.
	 * @return for each row, whether it was added
	 */
	public boolean[] addBankTransactions(UUID workspaceId, UUID importId, List<NewBankTransaction> transactions) {
		int[] counts = batch.batchUpdate("""
				INSERT INTO bank_transaction (workspace_id, import_batch_id, booked_on, description, reference,
				                              direction, amount_minor, fingerprint, occurrence_no)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
				ON CONFLICT ON CONSTRAINT bank_transaction_no_duplicates DO NOTHING""",
				transactions.stream()
					.map(row -> new Object[] { workspaceId, importId, row.bookedOn(), row.description(),
							row.reference(), row.direction().name(), row.amountMinor(), row.fingerprint(),
							row.occurrence() })
					.toList());
		boolean[] added = new boolean[counts.length];
		for (int i = 0; i < counts.length; i++) {
			added[i] = counts[i] == 1;
		}
		return added;
	}

	public void deleteImported(UUID workspaceId, UUID importId) {
		jdbc.sql("DELETE FROM invoice WHERE workspace_id = ? AND import_batch_id = ?")
			.params(workspaceId, importId)
			.update();
		jdbc.sql("DELETE FROM bank_transaction WHERE workspace_id = ? AND import_batch_id = ?")
			.params(workspaceId, importId)
			.update();
	}

}
