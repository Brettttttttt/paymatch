package com.paymatch.overview;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import com.paymatch.identity.Actor;

/** Each method runs one query, so its numbers all come from the same moment. */
@Service
public class Overview {

	private final JdbcClient jdbc;

	Overview(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public Totals totals(Actor actor) {
		return jdbc.sql("""
				SELECT p.received_minor, p.matched_minor, p.explained_minor,
				       p.received_minor - p.matched_minor - p.explained_minor AS unexplained_minor, i.owed_minor
				FROM (SELECT coalesce(sum(amount_minor), 0)::bigint AS received_minor,
				             coalesce(sum(allocated_minor), 0)::bigint AS matched_minor,
				             coalesce(sum(explained_minor), 0)::bigint AS explained_minor
				      FROM bank_transaction WHERE workspace_id = :workspace AND direction = 'IN') p,
				     (SELECT coalesce(sum(amount_minor - allocated_minor), 0)::bigint AS owed_minor
				      FROM invoice WHERE workspace_id = :workspace AND voided_at IS NULL) i""")
			.param("workspace", actor.workspaceId())
			.query(Totals.class)
			.single();
	}

	/** Recalculates every stored amount from the confirmed matches and active explanations. */
	public List<Difference> checkTheBooks(Actor actor) {
		return jdbc.sql("""
				WITH part AS (
				    SELECT a.invoice_id, m.bank_transaction_id, a.amount_minor
				    FROM payment_match m JOIN match_allocation a ON a.payment_match_id = m.id
				    WHERE m.workspace_id = :workspace AND m.status = 'CONFIRMED'
				), paid AS (
				    SELECT invoice_id, sum(amount_minor)::bigint AS total FROM part GROUP BY invoice_id
				), matched AS (
				    SELECT bank_transaction_id, sum(amount_minor)::bigint AS total FROM part GROUP BY bank_transaction_id
				), stored AS (
				    SELECT 'Paid on invoice ' || i.invoice_number AS record, i.allocated_minor AS stored_minor,
				           coalesce(p.total, 0) AS recalculated_minor
				    FROM invoice i LEFT JOIN paid p ON p.invoice_id = i.id
				    WHERE i.workspace_id = :workspace
				    UNION ALL
				    SELECT 'Matched on payment ' || t.booked_on || ' ' || t.description, t.allocated_minor,
				           coalesce(m.total, 0)
				    FROM bank_transaction t LEFT JOIN matched m ON m.bank_transaction_id = t.id
				    WHERE t.workspace_id = :workspace
				    UNION ALL
				    SELECT 'Explained on payment ' || t.booked_on || ' ' || t.description, t.explained_minor,
				           coalesce(e.amount_minor, 0)
				    FROM bank_transaction t
				    LEFT JOIN money_explanation e ON e.bank_transaction_id = t.id AND e.reversed_at IS NULL
				    WHERE t.workspace_id = :workspace
				)
				SELECT record, stored_minor, recalculated_minor FROM stored
				WHERE stored_minor <> recalculated_minor
				ORDER BY record""").param("workspace", actor.workspaceId()).query(Difference.class).list();
	}

}
