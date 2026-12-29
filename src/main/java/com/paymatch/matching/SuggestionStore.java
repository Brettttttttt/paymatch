package com.paymatch.matching;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.paymatch.matching.Suggestion.Combination;

@Repository
class SuggestionStore {

	private final JdbcTemplate batch;

	private final JdbcClient jdbc;

	SuggestionStore(JdbcTemplate batch, JdbcClient jdbc) {
		this.batch = batch;
		this.jdbc = jdbc;
	}

	List<OpenInvoice> openInvoices(UUID workspaceId) {
		return jdbc.sql("""
				SELECT id, invoice_number AS number, customer_name, issue_date, due_date,
				       amount_minor - allocated_minor AS owed_minor
				FROM invoice
				WHERE workspace_id = ? AND voided_at IS NULL AND allocated_minor < amount_minor""")
			.param(workspaceId)
			.query(OpenInvoice.class)
			.list();
	}

	List<OpenPayment> openPayments(UUID workspaceId) {
		return jdbc.sql("""
				SELECT id, booked_on, description, reference,
				       amount_minor - allocated_minor - explained_minor AS left_minor
				FROM bank_transaction
				WHERE workspace_id = ? AND direction = 'IN' AND allocated_minor + explained_minor < amount_minor
				ORDER BY booked_on, id""")
			.param(workspaceId)
			.query(OpenPayment.class)
			.list();
	}

	Set<Combination> rejected(UUID workspaceId) {
		return new HashSet<>(
				load(workspaceId, "REJECTED").values().stream().map(Suggestion::combination).toList());
	}

	Map<Suggestion, UUID> openSuggestions(UUID workspaceId) {
		Map<Suggestion, UUID> suggestions = new HashMap<>();
		load(workspaceId, "SUGGESTED").forEach((id, suggestion) -> suggestions.put(suggestion, id));
		return suggestions;
	}

	void supersede(Collection<UUID> matchIds) {
		batch.batchUpdate("UPDATE payment_match SET status = 'SUPERSEDED' WHERE id = ?",
				matchIds.stream().map(id -> new Object[] { id }).toList());
	}

	void add(UUID workspaceId, List<Suggestion> suggestions) {
		// Asking for the IDs first lets both tables be filled in batches.
		List<UUID> ids = jdbc.sql("SELECT uuidv7() FROM generate_series(1, ?)")
			.param(suggestions.size())
			.query(UUID.class)
			.list();
		List<Object[]> matches = new ArrayList<>();
		List<Object[]> allocations = new ArrayList<>();
		for (int i = 0; i < suggestions.size(); i++) {
			UUID id = ids.get(i);
			Suggestion suggestion = suggestions.get(i);
			matches.add(new Object[] { id, workspaceId, suggestion.paymentId(), suggestion.rule(),
					suggestion.confidence().name(), suggestion.reason() });
			suggestion.allocations()
				.forEach((invoiceId, amount) -> allocations.add(new Object[] { workspaceId, id, invoiceId, amount }));
		}
		batch.batchUpdate("""
				INSERT INTO payment_match (id, workspace_id, bank_transaction_id, status, method,
				                           rule_code, confidence, reason)
				VALUES (?, ?, ?, 'SUGGESTED', 'RULE', ?, ?, ?)""", matches);
		batch.batchUpdate("""
				INSERT INTO match_allocation (workspace_id, payment_match_id, invoice_id, amount_minor)
				VALUES (?, ?, ?, ?)""", allocations);
	}

	/** Only matches made by a rule. The query returns one row per invoice in a match. */
	private Map<UUID, Suggestion> load(UUID workspaceId, String status) {
		Map<UUID, Suggestion> matches = new HashMap<>();
		jdbc.sql("""
				SELECT m.id, m.bank_transaction_id, m.rule_code, m.confidence, m.reason, a.invoice_id, a.amount_minor
				FROM payment_match m JOIN match_allocation a ON a.payment_match_id = m.id
				WHERE m.workspace_id = ? AND m.status = ? AND m.method = 'RULE'""")
			.params(workspaceId, status)
			.query((ResultSet row) -> {
				matches.computeIfAbsent(row.getObject("id", UUID.class), id -> readMatch(row))
					.allocations()
					.put(row.getObject("invoice_id", UUID.class), row.getLong("amount_minor"));
			});
		return matches;
	}

	private static Suggestion readMatch(ResultSet row) {
		try {
			return new Suggestion(row.getObject("bank_transaction_id", UUID.class), row.getInt("rule_code"),
					Confidence.valueOf(row.getString("confidence")), row.getString("reason"), new HashMap<>());
		}
		catch (SQLException ex) {
			throw new IllegalStateException("Could not read a saved match", ex);
		}
	}

}
