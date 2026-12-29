package com.paymatch;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.paymatch.identity.Actor;
import com.paymatch.imports.ImportService;
import com.paymatch.matching.ExplanationCategory;
import com.paymatch.matching.Explanations;
import com.paymatch.matching.InvoiceVoiding;
import com.paymatch.matching.ManualMatch;
import com.paymatch.matching.MatchDecisions;

import jakarta.persistence.EntityManager;

/** The other tests connect as the database owner. This one proves the limited user can do the whole job. */
class ApplicationPermissionsTest extends DatabaseTest {

	@Autowired
	ImportService imports;

	@Autowired
	MatchDecisions decisions;

	@Autowired
	Explanations explanations;

	@Autowired
	InvoiceVoiding voiding;

	@Autowired
	EntityManager entities;

	@Test
	void theLimitedDatabaseUserCanMakeEveryKindOfDecision() {
		Actor actor = data.actor();
		Books books = new Books(jdbc, actor);
		jdbc.sql("SET LOCAL ROLE paymatch_app").update();
		UUID invoices = imports.importInvoices(actor, "invoices.csv", Csv.sampleInvoices()).importId();
		UUID bank = imports.importBankTransactions(actor, "bank.csv", Csv.sampleBankTransactions()).importId();

		UUID confirmed = decisions.confirm(actor, books.suggestion("INV-001")).matchId();
		decisions.reverse(actor, confirmed);
		decisions.reject(actor, books.suggestion("INV-006"));
		UUID byHand = decisions
			.matchByHand(actor,
					new ManualMatch(UUID.randomUUID(), books.payment("CASH DEPOSIT"),
							Map.of(books.invoice("INV-005"), 9_000L)))
			.matchId();
		decisions.reverse(actor, byHand);
		explanations.reverse(actor, explanations.explain(actor, books.payment("CASH DEPOSIT"),
				ExplanationCategory.CASH_SALE, "Weekend stall"));
		voiding.voidInvoice(actor, books.invoice("INV-004"), "Wrong customer");
		entities.flush();
		entities.clear();
		imports.undo(actor, bank);
		imports.undo(actor, invoices);

		assertThat(books.history()).hasSize(12).endsWith("INVOICE_VOIDED", "IMPORT_UNDONE", "IMPORT_UNDONE");
	}

}
