package com.paymatch.demo;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paymatch.error.TooManyRequestsException;
import com.paymatch.identity.Actor;
import com.paymatch.identity.SignedIn;
import com.paymatch.imports.ImportResult;
import com.paymatch.imports.ImportService;

/** Gives each visitor a private workspace with the sample files already imported. */
@Service
public class Demos {

	private static final String NAME = "Demo business";

	private static final String BANK_FILE = "sample-bank-transactions.csv";

	private final JdbcClient jdbc;

	private final ImportService imports;

	private final DemoSettings settings;

	Demos(JdbcClient jdbc, ImportService imports, DemoSettings settings) {
		this.jdbc = jdbc;
		this.imports = imports;
		this.settings = settings;
	}

	@Transactional
	public SignedIn start() {
		// Only one demo is counted and created at a time, so the limit cannot be passed by a burst of clicks.
		jdbc.sql("SELECT pg_advisory_xact_lock(hashtext('paymatch.demo'))::text").query(String.class).single();
		int active = jdbc.sql("SELECT count(*) FROM workspace WHERE is_demo AND expires_at > now()")
			.query(Integer.class)
			.single();
		if (active >= settings.maxActive()) {
			throw new TooManyRequestsException("Too many demos are running. Please try again later");
		}

		Instant expiresAt = Instant.now().plus(settings.lifetime()).truncatedTo(ChronoUnit.SECONDS);
		UUID workspace = jdbc
			.sql("INSERT INTO workspace (name, is_demo, expires_at) VALUES (?, true, to_timestamp(?)) RETURNING id")
			.params(NAME, expiresAt.getEpochSecond())
			.query(UUID.class)
			.single();
		UUID user = jdbc.sql("INSERT INTO app_user (workspace_id) VALUES (?) RETURNING id")
			.param(workspace)
			.query(UUID.class)
			.single();
		Actor actor = new Actor(workspace, user);
		imports.importInvoices(actor, "sample-invoices.csv", SampleFiles.invoices());
		importBankFileAgain(actor);
		return new SignedIn(actor, NAME, true, expiresAt);
	}

	/** Lets a visitor see that a repeated import changes nothing. */
	@Transactional
	public ImportResult importBankFileAgain(Actor actor) {
		return imports.importBankTransactions(actor, BANK_FILE, SampleFiles.bankTransactions());
	}

}
