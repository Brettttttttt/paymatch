package com.paymatch.identity;

import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.paymatch.error.NotFoundException;

/** Makes changes inside one workspace happen one at a time. Other workspaces are not blocked. */
@Component
public class WorkspaceLock {

	private final JdbcClient jdbc;

	WorkspaceLock(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** PostgreSQL holds the lock until the caller's transaction ends, so there must be one. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void acquire(UUID workspaceId) {
		jdbc.sql("SELECT id FROM workspace WHERE id = ? FOR UPDATE")
			.param(workspaceId)
			.query(UUID.class)
			.optional()
			.orElseThrow(() -> new NotFoundException("Workspace not found"));
	}

}
