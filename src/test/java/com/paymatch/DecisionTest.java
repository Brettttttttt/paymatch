package com.paymatch;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

import com.paymatch.identity.Actor;
import com.paymatch.imports.ImportService;
import com.paymatch.matching.Explanations;
import com.paymatch.matching.InvoiceVoiding;
import com.paymatch.matching.MatchDecisions;
import com.paymatch.overview.Overview;
import com.paymatch.overview.Totals;

/**
 * Starts from the imported sample files. Each service call commits, as it does in the real application, so
 * every test gets its own workspace instead of a rollback.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
abstract class DecisionTest extends DatabaseTest {

	@Autowired
	ImportService imports;

	@Autowired
	MatchDecisions decisions;

	@Autowired
	Explanations explanations;

	@Autowired
	InvoiceVoiding voiding;

	@Autowired
	Overview overview;

	Actor actor;

	Books books;

	@BeforeEach
	void importTheSample() {
		actor = data.actor();
		books = new Books(jdbc, actor);
		imports.importInvoices(actor, "invoices.csv", Csv.sampleInvoices());
		imports.importBankTransactions(actor, "bank.csv", Csv.sampleBankTransactions());
	}

	@AfterEach
	void theBooksStillAddUp() {
		assertThat(overview.checkTheBooks(actor)).isEmpty();
	}

	Totals totals() {
		return overview.totals(actor);
	}

}
