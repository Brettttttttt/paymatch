package com.paymatch;

import org.junit.jupiter.api.Test;

class WorkspaceSchemaTest extends DatabaseTest {

	@Test
	void demoWorkspaceMustExpire() {
		assertViolates("workspace_only_demos_expire",
				() -> jdbc.sql("INSERT INTO workspace (name, is_demo) VALUES ('Demo', true)").update());
	}

	@Test
	void emailIsUniqueWhateverItsCapitals() {
		addUserWithEmail("owner@example.com");

		assertViolates("app_user_email_key", () -> addUserWithEmail("Owner@Example.com"));
	}

	private void addUserWithEmail(String email) {
		jdbc.sql("INSERT INTO app_user (workspace_id, email, password_hash) VALUES (?, ?, 'not-a-real-hash')")
			.params(data.workspace(), email)
			.update();
	}

}
