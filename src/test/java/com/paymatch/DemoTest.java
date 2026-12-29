package com.paymatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import com.paymatch.demo.DemoCleanup;
import com.paymatch.demo.Demos;
import com.paymatch.identity.Actor;

class DemoTest extends HttpTest {

	@Autowired
	Demos demos;

	@Autowired
	DemoCleanup cleanup;

	@Autowired
	JdbcConnectionDetails database;

	@Test
	void aVisitorGetsAWorkspaceWithMatchesWaiting() {
		Browser visitor = newBrowser();

		assertThat(visitor.post("/api/demo").body().path("demo").asBoolean()).isTrue();

		assertThat(visitor.get("/api/bank-transactions?status=NEEDS_REVIEW").body().path("items").size()).isEqualTo(6);
		assertThat(visitor.get("/api/overview").body().path("receivedMinor").asLong()).isEqualTo(204_000);
	}

	@Test
	void importingTheBankFileAgainChangesNothing() {
		Browser visitor = newBrowser();
		visitor.post("/api/demo");
		visitor.post("/api/matches/confirm-strong");
		var before = visitor.get("/api/overview").body();

		var result = visitor.post("/api/demo/reimport").body();

		assertThat(result.path("rowsAdded").asInt()).isZero();
		assertThat(result.path("skipped").size()).isEqualTo(7);
		assertThat(visitor.get("/api/overview").body()).isEqualTo(before);
	}

	@Test
	void visitorsCannotUploadAndAccountsCannotUseTheSample() {
		Browser visitor = newBrowser();
		visitor.post("/api/demo");

		assertThat(visitor.upload("/api/imports/invoices", "mine.csv", Csv.sampleInvoices()).status()).isEqualTo(403);
		assertThat(visitor.upload("/api/imports/bank-transactions", "mine.csv", Csv.sampleBankTransactions()).status())
			.isEqualTo(403);
		assertThat(newBusiness().browser().post("/api/demo/reimport").status()).isEqualTo(403);
	}

	@Test
	void twoVisitorsDoNotShareAWorkspace() {
		Browser first = newBrowser();
		Browser second = newBrowser();
		first.post("/api/demo");
		second.post("/api/demo");

		first.post("/api/matches/confirm-strong");

		assertThat(first.get("/api/overview").body().path("matchedMinor").asLong()).isEqualTo(50_000);
		assertThat(second.get("/api/overview").body().path("matchedMinor").asLong()).isZero();
	}

	@Test
	void cleanupDeletesExpiredDemosAndNothingElse() {
		createCleanupLogin();
		Actor expired = demos.start().actor();
		Actor active = demos.start().actor();
		Business business = newBusiness();
		jdbc.sql("UPDATE workspace SET expires_at = now() - interval '1 minute' WHERE id = ?")
			.param(expired.workspaceId())
			.update();

		assertThat(cleanup.deleteExpired()).isEqualTo(1);

		assertThat(exists(expired)).isFalse();
		assertThat(exists(active)).isTrue();
		assertThat(exists(business.actor())).isTrue();
		assertThat(new Books(jdbc, active).history()).hasSize(2);
		assertThat(new Books(jdbc, expired).history()).isEmpty();
	}

	@Test
	void theCleanupUserCannotTouchAnyTable() {
		createCleanupLogin();
		JdbcClient janitor = JdbcClient
			.create(new DriverManagerDataSource(database.getJdbcUrl(), "paymatch_janitor", "local-only"));

		for (String sql : new String[] { "SELECT count(*) FROM invoice", "DELETE FROM audit_event",
				"DELETE FROM workspace" }) {
			assertThatThrownBy(() -> janitor.sql(sql).update()).hasMessageContaining("permission denied");
		}
		assertThatThrownBy(() -> {
			try (var connection = new DriverManagerDataSource(database.getJdbcUrl(), "test", "test").getConnection();
					var statement = connection.createStatement()) {
				statement.execute("SET ROLE paymatch_app");
				statement.execute("SELECT delete_expired_demos()");
			}
		}).hasMessageContaining("permission denied for function delete_expired_demos");
	}

	private void createCleanupLogin() {
		jdbc.sql("""
				DO $$ BEGIN
				    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'paymatch_janitor') THEN
				        CREATE ROLE paymatch_janitor LOGIN PASSWORD 'local-only' IN ROLE paymatch_cleanup;
				    END IF;
				END $$""").update();
	}

	private boolean exists(Actor actor) {
		return jdbc.sql("SELECT EXISTS (SELECT 1 FROM workspace WHERE id = ?)")
			.param(actor.workspaceId())
			.query(Boolean.class)
			.single();
	}

}
