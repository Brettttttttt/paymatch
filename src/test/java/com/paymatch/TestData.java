package com.paymatch;

import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;

import com.paymatch.identity.Actor;

/** Inserts valid rows, so each test only spells out what it is about. */
class TestData {

	private final JdbcClient jdbc;

	TestData(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	UUID workspace() {
		return insert("INSERT INTO workspace (name) VALUES ('Kedai Aman') RETURNING id");
	}

	Actor actor() {
		UUID workspace = workspace();
		return new Actor(workspace, user(workspace));
	}

	UUID user(UUID workspace) {
		return insert("INSERT INTO app_user (workspace_id) VALUES (?) RETURNING id", workspace);
	}

	UUID importBatch(UUID workspace, String type) {
		return insert("""
				INSERT INTO import_batch (workspace_id, type, filename, rows_added, rows_skipped, created_by)
				VALUES (?, ?, 'sample.csv', 1, 0, ?) RETURNING id""", workspace, type, user(workspace));
	}

	UUID invoice(UUID workspace, String number, long amountMinor) {
		return insert("""
				INSERT INTO invoice (workspace_id, import_batch_id, invoice_number, customer_name,
				                     issue_date, due_date, amount_minor)
				VALUES (?, ?, ?, 'Bina Jaya', '2027-01-04', '2027-02-03', ?) RETURNING id""",
				workspace, importBatch(workspace, "INVOICES"), number, amountMinor);
	}

	UUID payment(UUID workspace, long amountMinor) {
		return bankTransaction(workspace, "IN", amountMinor, UUID.randomUUID().toString(), 1);
	}

	UUID bankTransaction(UUID workspace, String direction, long amountMinor, String fingerprint, int occurrence) {
		return insert("""
				INSERT INTO bank_transaction (workspace_id, import_batch_id, booked_on, description,
				                              direction, amount_minor, fingerprint, occurrence_no)
				VALUES (?, ?, '2027-01-10', 'TRANSFER', ?, ?, ?, ?) RETURNING id""",
				workspace, importBatch(workspace, "BANK_TRANSACTIONS"), direction, amountMinor, fingerprint,
				occurrence);
	}

	UUID suggestion(UUID workspace, UUID payment) {
		return insert("""
				INSERT INTO payment_match (workspace_id, bank_transaction_id, status, method,
				                           rule_code, confidence, reason)
				VALUES (?, ?, 'SUGGESTED', 'RULE', 1, 'STRONG', 'Invoice number found') RETURNING id""",
				workspace, payment);
	}

	UUID manualMatch(UUID workspace, UUID payment, UUID requestId) {
		return insert("""
				INSERT INTO payment_match (workspace_id, bank_transaction_id, status, method, reason,
				                           request_id, decided_by, decided_at)
				VALUES (?, ?, 'CONFIRMED', 'MANUAL', 'Matched by hand', ?, ?, now()) RETURNING id""",
				workspace, payment, requestId, user(workspace));
	}

	UUID allocation(UUID workspace, UUID match, UUID invoice, long amountMinor) {
		return insert("""
				INSERT INTO match_allocation (workspace_id, payment_match_id, invoice_id, amount_minor)
				VALUES (?, ?, ?, ?) RETURNING id""", workspace, match, invoice, amountMinor);
	}

	UUID explanation(UUID workspace, UUID payment, long amountMinor) {
		return insert("""
				INSERT INTO money_explanation (workspace_id, bank_transaction_id, category, note,
				                               amount_minor, created_by)
				VALUES (?, ?, 'CASH_SALE', 'Weekend stall', ?, ?) RETURNING id""",
				workspace, payment, amountMinor, user(workspace));
	}

	UUID auditEvent(UUID workspace) {
		return insert("""
				INSERT INTO audit_event (workspace_id, action, entity_type, entity_id)
				VALUES (?, 'MATCH_CONFIRMED', 'PAYMENT_MATCH', uuidv7()) RETURNING id""", workspace);
	}

	private UUID insert(String sql, Object... params) {
		return jdbc.sql(sql).params(params).query(UUID.class).single();
	}

}
