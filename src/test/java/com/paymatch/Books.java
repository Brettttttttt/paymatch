package com.paymatch;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;

import com.paymatch.identity.Actor;

/** Looks up records in one workspace by the names a person would use. */
record Books(JdbcClient jdbc, Actor actor) {

	UUID suggestion(String invoiceNumber) {
		return match(invoiceNumber, "SUGGESTED");
	}

	UUID match(String invoiceNumber, String status) {
		return jdbc.sql("""
				SELECT m.id FROM payment_match m
				JOIN match_allocation a ON a.payment_match_id = m.id
				JOIN invoice i ON i.id = a.invoice_id
				WHERE m.workspace_id = ? AND i.invoice_number = ? AND m.status = ?""")
			.params(actor.workspaceId(), invoiceNumber, status)
			.query(UUID.class)
			.single();
	}

	UUID invoice(String number) {
		return jdbc.sql("SELECT id FROM invoice WHERE workspace_id = ? AND invoice_number = ? AND voided_at IS NULL")
			.params(actor.workspaceId(), number)
			.query(UUID.class)
			.single();
	}

	UUID payment(String text) {
		return jdbc
			.sql("SELECT id FROM bank_transaction WHERE workspace_id = ? AND trim(description || ' ' || reference) = ?")
			.params(actor.workspaceId(), text)
			.query(UUID.class)
			.single();
	}

	String status(UUID matchId) {
		return jdbc.sql("SELECT status FROM payment_match WHERE id = ?").param(matchId).query(String.class).single();
	}

	int countMatches(String status) {
		return jdbc.sql("SELECT count(*) FROM payment_match WHERE workspace_id = ? AND status = ?")
			.params(actor.workspaceId(), status)
			.query(Integer.class)
			.single();
	}

	List<String> history() {
		return jdbc.sql("SELECT action FROM audit_event WHERE workspace_id = ? ORDER BY id")
			.param(actor.workspaceId())
			.query(String.class)
			.list();
	}

}
