package com.paymatch.matching;

import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Finds and clears the matches and explanations that use rows from one import. */
@Repository
public class ImportedDecisions {

	private static final String MATCHES = """
			workspace_id = :workspace AND (
			    bank_transaction_id IN (
			        SELECT id FROM bank_transaction WHERE workspace_id = :workspace AND import_batch_id = :import)
			    OR id IN (
			        SELECT a.payment_match_id FROM match_allocation a JOIN invoice i ON i.id = a.invoice_id
			        WHERE i.workspace_id = :workspace AND i.import_batch_id = :import))
			""";

	private static final String EXPLANATIONS = """
			workspace_id = :workspace AND bank_transaction_id IN (
			    SELECT id FROM bank_transaction WHERE workspace_id = :workspace AND import_batch_id = :import)
			""";

	private final JdbcClient jdbc;

	ImportedDecisions(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public boolean anyActive(UUID workspaceId, UUID importId) {
		return jdbc
			.sql("SELECT EXISTS (SELECT 1 FROM payment_match WHERE status = 'CONFIRMED' AND " + MATCHES + ")"
					+ " OR EXISTS (SELECT 1 FROM money_explanation WHERE reversed_at IS NULL AND " + EXPLANATIONS + ")")
			.param("workspace", workspaceId)
			.param("import", importId)
			.query(Boolean.class)
			.single();
	}

	/** Reversed decisions are deleted too. The audit history still shows that they happened. */
	public void deleteInactive(UUID workspaceId, UUID importId) {
		jdbc.sql("DELETE FROM payment_match WHERE status <> 'CONFIRMED' AND " + MATCHES)
			.param("workspace", workspaceId)
			.param("import", importId)
			.update();
		jdbc.sql("DELETE FROM money_explanation WHERE reversed_at IS NOT NULL AND " + EXPLANATIONS)
			.param("workspace", workspaceId)
			.param("import", importId)
			.update();
	}

}
