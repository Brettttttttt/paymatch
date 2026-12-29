package com.paymatch.imports;

import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.paymatch.error.NotFoundException;
import com.paymatch.identity.Actor;

@Repository
class ImportBatches {

	private static final int MAX_FILENAME = 200;

	record Batch(String filename, boolean undone) {
	}

	private final JdbcClient jdbc;

	ImportBatches(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	UUID start(Actor actor, String type, String filename) {
		return jdbc.sql("""
				INSERT INTO import_batch (workspace_id, type, filename, rows_added, rows_skipped, created_by)
				VALUES (?, ?, ?, 0, 0, ?) RETURNING id""")
			.params(actor.workspaceId(), type, filename, actor.userId())
			.query(UUID.class)
			.single();
	}

	void finish(UUID importId, int added, int skipped) {
		jdbc.sql("UPDATE import_batch SET rows_added = ?, rows_skipped = ? WHERE id = ?")
			.params(added, skipped, importId)
			.update();
	}

	Batch find(Actor actor, UUID importId) {
		return jdbc
			.sql("SELECT filename, undone_at IS NOT NULL AS undone FROM import_batch WHERE workspace_id = ? AND id = ?")
			.params(actor.workspaceId(), importId)
			.query(Batch.class)
			.optional()
			.orElseThrow(() -> new NotFoundException("Import not found"));
	}

	void markUndone(Actor actor, UUID importId) {
		jdbc.sql("UPDATE import_batch SET undone_by = ?, undone_at = now() WHERE workspace_id = ? AND id = ?")
			.params(actor.userId(), actor.workspaceId(), importId)
			.update();
	}

	static String cleanFilename(String filename) {
		String name = filename == null ? "" : filename.replaceAll("\\p{Cntrl}", "").strip();
		if (name.isEmpty()) {
			return "unnamed.csv";
		}
		return name.length() > MAX_FILENAME ? name.substring(0, MAX_FILENAME) : name;
	}

}
