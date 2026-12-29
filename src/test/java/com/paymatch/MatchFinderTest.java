package com.paymatch;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.paymatch.identity.Actor;
import com.paymatch.imports.ImportService;
import com.paymatch.matching.MatchFinder;

class MatchFinderTest extends DatabaseTest {

	@Autowired
	ImportService imports;

	@Autowired
	MatchFinder finder;

	private Actor actor;

	@BeforeEach
	void importTheSample() {
		actor = data.actor();
		jdbc.sql("SET LOCAL ROLE paymatch_app").update();
		imports.importInvoices(actor, "invoices.csv", Csv.sampleInvoices());
		imports.importBankTransactions(actor, "bank.csv", Csv.sampleBankTransactions());
	}

	@Test
	void everySampleRowGetsTheExpectedSuggestion() {
		assertThat(matches("SUGGESTED")).containsExactly(
				"TRANSFER INV-001 | rule 1 STRONG | INV-001 50000",
				"BINA JAYA INV-002 | rule 2 LIKELY | INV-002 70000",
				"TRANSFER INV-003 | rule 2 LIKELY | INV-003 30000",
				"SINAR CAFE TRANSFER | rule 3 LIKELY | INV-006 18000",
				"TRANSFER | rule 4 POSSIBLE | INV-004 25000",
				"TRANSFER | rule 4 POSSIBLE | INV-005 25000");
	}

	@Test
	void findingMatchesAgainChangesNothing() {
		List<UUID> before = ids();

		assertThat(finder.findMatches(actor)).isZero();
		imports.importBankTransactions(actor, "bank.csv", Csv.sampleBankTransactions());

		assertThat(ids()).isEqualTo(before);
	}

	@Test
	void theOrderOfImportsDoesNotMatter() {
		List<String> expected = matches("SUGGESTED");
		actor = data.actor();
		imports.importBankTransactions(actor, "bank.csv", Csv.sampleBankTransactions());
		assertThat(matches("SUGGESTED")).isEmpty();

		imports.importInvoices(actor, "invoices.csv", Csv.sampleInvoices());

		assertThat(matches("SUGGESTED")).isEqualTo(expected);
	}

	@Test
	void aSuggestionThatNoLongerFitsIsReplaced() {
		jdbc.sql("UPDATE invoice SET allocated_minor = 80000 WHERE workspace_id = ? AND invoice_number = 'INV-002'")
			.param(actor.workspaceId())
			.update();

		assertThat(finder.findMatches(actor)).isEqualTo(1);

		assertThat(matches("SUPERSEDED")).containsExactly("BINA JAYA INV-002 | rule 2 LIKELY | INV-002 70000");
		assertThat(matches("SUGGESTED")).contains("BINA JAYA INV-002 | rule 2 LIKELY | INV-002 40000");
	}

	@Test
	void finishedPaymentsAndInvoicesAreLeftAlone() {
		jdbc.sql("UPDATE bank_transaction SET allocated_minor = amount_minor WHERE workspace_id = ? AND direction = 'IN'")
			.param(actor.workspaceId())
			.update();

		finder.findMatches(actor);

		assertThat(matches("SUGGESTED")).isEmpty();
		assertThat(matches("SUPERSEDED")).hasSize(6);
	}

	@Test
	void aRejectedSuggestionStaysRejected() {
		UUID user = actor.userId();
		jdbc.sql("""
				UPDATE payment_match SET status = 'REJECTED', decided_by = ?, decided_at = now()
				WHERE workspace_id = ? AND rule_code = 1""").params(user, actor.workspaceId()).update();

		assertThat(finder.findMatches(actor)).isZero();
		assertThat(matches("SUGGESTED")).hasSize(5);
	}

	private List<UUID> ids() {
		return jdbc.sql("SELECT id FROM payment_match WHERE workspace_id = ? ORDER BY id")
			.param(actor.workspaceId())
			.query(UUID.class)
			.list();
	}

	private List<String> matches(String status) {
		return jdbc.sql("""
				SELECT trim(t.description || ' ' || t.reference) || ' | rule ' || m.rule_code || ' ' || m.confidence
				       || ' | ' || i.invoice_number || ' ' || a.amount_minor
				FROM payment_match m
				JOIN bank_transaction t ON t.id = m.bank_transaction_id
				JOIN match_allocation a ON a.payment_match_id = m.id
				JOIN invoice i ON i.id = a.invoice_id
				WHERE m.workspace_id = ? AND m.status = ?
				ORDER BY t.booked_on, i.invoice_number""")
			.params(actor.workspaceId(), status)
			.query(String.class)
			.list();
	}

}
