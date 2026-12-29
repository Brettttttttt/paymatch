package com.paymatch.audit;

import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.paymatch.identity.Actor;

import tools.jackson.databind.json.JsonMapper;

@Component
public class AuditLog {

	private final JdbcClient jdbc;

	private final JsonMapper json;

	AuditLog(JdbcClient jdbc, JsonMapper json) {
		this.jdbc = jdbc;
		this.json = json;
	}

	/** Joins the caller's transaction, so a change and its history are saved together or not at all. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void record(Actor actor, AuditAction action, UUID entityId, Map<String, ?> details) {
		jdbc.sql("""
				INSERT INTO audit_event (workspace_id, actor_id, action, entity_type, entity_id, details)
				VALUES (?, ?, ?, ?, ?, CAST(? AS jsonb))""")
			.params(actor.workspaceId(), actor.userId(), action.name(), action.entityType(), entityId,
					json.writeValueAsString(details))
			.update();
	}

}
