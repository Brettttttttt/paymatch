package com.paymatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HistorySchemaTest extends DatabaseTest {

	private UUID workspace;

	@BeforeEach
	void actAsTheApplication() {
		workspace = data.workspace();
		jdbc.sql("SET LOCAL ROLE paymatch_app").update();
	}

	@Test
	void applicationCanAddAndReadHistory() {
		UUID event = data.auditEvent(workspace);

		assertThat(jdbc.sql("SELECT action FROM audit_event WHERE id = ?").param(event).query(String.class).single())
			.isEqualTo("MATCH_CONFIRMED");
	}

	@Test
	void applicationCannotRewriteHistory() {
		UUID event = data.auditEvent(workspace);

		assertThatThrownBy(
				() -> jdbc.sql("UPDATE audit_event SET action = 'NOTHING' WHERE id = ?").param(event).update())
			.hasMessageContaining("permission denied for table audit_event");
	}

	@Test
	void applicationCannotDeleteHistory() {
		UUID event = data.auditEvent(workspace);

		assertThatThrownBy(() -> jdbc.sql("DELETE FROM audit_event WHERE id = ?").param(event).update())
			.hasMessageContaining("permission denied for table audit_event");
	}

}
