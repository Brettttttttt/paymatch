package com.paymatch.api;

import java.time.Instant;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.annotation.JsonRawValue;
import com.paymatch.identity.Actor;

@RestController
class HistoryController {

	private final JdbcClient jdbc;

	HistoryController(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * One past decision.
	 * @param details already JSON in the database
	 * @param reversible whether the match or explanation is still in effect
	 */
	record HistoryView(UUID id, String action, UUID entityId, @JsonRawValue String details, Instant occurredAt,
			String actorEmail, boolean reversible) {
	}

	@GetMapping("/api/history")
	Page<HistoryView> list(@CurrentActor Actor actor, @RequestParam(defaultValue = "0") int page) {
		return Page.load(page, offset -> jdbc.sql("""
				SELECT e.id, e.action, e.entity_id, e.details::text AS details, e.occurred_at, u.email AS actor_email,
				       (e.action = 'MATCH_CONFIRMED' AND EXISTS (
				            SELECT 1 FROM payment_match m WHERE m.id = e.entity_id AND m.status = 'CONFIRMED'))
				       OR (e.action = 'MONEY_EXPLAINED' AND EXISTS (
				            SELECT 1 FROM money_explanation x WHERE x.id = e.entity_id AND x.reversed_at IS NULL))
				           AS reversible
				FROM audit_event e LEFT JOIN app_user u ON u.id = e.actor_id
				WHERE e.workspace_id = ? ORDER BY e.id DESC LIMIT ? OFFSET ?""")
			.params(actor.workspaceId(), Page.SIZE + 1, offset)
			.query(HistoryView.class)
			.list());
	}

}
