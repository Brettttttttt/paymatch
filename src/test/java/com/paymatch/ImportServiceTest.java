package com.paymatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.paymatch.error.ConflictException;
import com.paymatch.error.NotFoundException;
import com.paymatch.identity.Actor;
import com.paymatch.imports.ImportResult;
import com.paymatch.imports.ImportService;
import com.paymatch.imports.InvalidFileException;
import com.paymatch.imports.RowError;

class ImportServiceTest extends DatabaseTest {

	private static final String INVOICE = "INV-001,Bina Jaya,2027-01-04,2027-02-03,500.00";

	private static final String PAYMENT = "2027-01-18,TRANSFER,,50.00,";

	@Autowired
	ImportService imports;

	private Actor actor;

	@BeforeEach
	void actAsTheApplication() {
		actor = data.actor();
		jdbc.sql("SET LOCAL ROLE paymatch_app").update();
	}

	@Test
	void importingTheSampleFilesTwiceAddsNothingNew() {
		assertThat(imports.importInvoices(actor, "invoices.csv", Csv.sampleInvoices()).rowsAdded()).isEqualTo(6);
		assertThat(imports.importBankTransactions(actor, "bank.csv", Csv.sampleBankTransactions()).rowsAdded())
			.isEqualTo(7);

		ImportResult invoicesAgain = imports.importInvoices(actor, "invoices.csv", Csv.sampleInvoices());
		ImportResult bankAgain = imports.importBankTransactions(actor, "bank.csv", Csv.sampleBankTransactions());

		assertThat(invoicesAgain.rowsAdded()).isZero();
		assertThat(invoicesAgain.skipped()).hasSize(6);
		assertThat(bankAgain.rowsAdded()).isZero();
		assertThat(bankAgain.skipped()).hasSize(7)
			.first()
			.isEqualTo(new ImportResult.SkippedRow(2, "2027-01-18 TRANSFER INV-001"));
		assertThat(count("invoice")).isEqualTo(6);
		assertThat(count("bank_transaction")).isEqualTo(7);
	}

	@Test
	void twoGenuineIdenticalPaymentsAreBothKept() {
		byte[] file = Csv.bankTransactions(PAYMENT, PAYMENT);

		assertThat(imports.importBankTransactions(actor, "bank.csv", file).rowsAdded()).isEqualTo(2);
		assertThat(imports.importBankTransactions(actor, "bank.csv", file).rowsAdded()).isZero();
	}

	@Test
	void anOverlappingStatementAddsOnlyTheNewRows() {
		imports.importBankTransactions(actor, "week-1.csv", Csv.bankTransactions(PAYMENT));

		ImportResult result = imports.importBankTransactions(actor, "week-2.csv",
				Csv.bankTransactions(PAYMENT, "2027-01-19,TRANSFER,,50.00,"));

		assertThat(result.rowsAdded()).isEqualTo(1);
		assertThat(result.skipped()).extracting(ImportResult.SkippedRow::row).containsExactly(2);
	}

	@Test
	void aChangedInvoiceRejectsTheWholeFile() {
		imports.importInvoices(actor, "invoices.csv", Csv.invoices(INVOICE));

		InvalidFileException error = catchThrowableOfType(InvalidFileException.class,
				() -> imports.importInvoices(actor, "invoices.csv",
						Csv.invoices("INV-002,Bina Jaya,2027-01-04,2027-02-03,10.00",
								"INV-001,Bina Jaya,2027-01-04,2027-02-03,999.00")));

		assertThat(error.rowErrors())
			.containsExactly(new RowError(3, "INV-001 already exists with different details"));
		assertThat(count("invoice")).isEqualTo(1);
	}

	@Test
	void aVoidedInvoiceCanBeImportedAgainWithNewDetails() {
		imports.importInvoices(actor, "invoices.csv", Csv.invoices(INVOICE));
		jdbc.sql("UPDATE invoice SET voided_at = now(), void_reason = 'Wrong amount' WHERE workspace_id = ?")
			.param(actor.workspaceId())
			.update();

		assertThat(imports
			.importInvoices(actor, "fixed.csv", Csv.invoices("INV-001,Bina Jaya,2027-01-04,2027-02-03,999.00"))
			.rowsAdded()).isEqualTo(1);
	}

	@Test
	void workspacesDoNotSeeEachOthersRows() {
		imports.importInvoices(actor, "invoices.csv", Csv.invoices(INVOICE));
		imports.importBankTransactions(actor, "bank.csv", Csv.bankTransactions(PAYMENT));
		Actor other = data.actor();

		assertThat(imports.importInvoices(other, "invoices.csv", Csv.invoices(INVOICE)).rowsAdded()).isEqualTo(1);
		assertThat(imports.importBankTransactions(other, "bank.csv", Csv.bankTransactions(PAYMENT)).rowsAdded())
			.isEqualTo(1);
	}

	@Test
	void undoLetsTheSameFileBeImportedAgain() {
		UUID importId = imports.importBankTransactions(actor, "bank.csv", Csv.sampleBankTransactions()).importId();

		imports.undo(actor, importId);

		assertThat(count("bank_transaction")).isZero();
		assertThat(imports.importBankTransactions(actor, "bank.csv", Csv.sampleBankTransactions()).rowsAdded())
			.isEqualTo(7);
		assertThat(history()).containsExactly("IMPORT_ADDED", "IMPORT_UNDONE", "IMPORT_ADDED");
	}

	@Test
	void undoClearsSuggestionsButNotConfirmedMatches() {
		UUID importId = imports.importBankTransactions(actor, "bank.csv", Csv.bankTransactions(PAYMENT)).importId();
		UUID payment = onlyPayment();
		UUID invoice = data.invoice(actor.workspaceId(), "INV-009", 5_000);
		data.allocation(actor.workspaceId(), data.suggestion(actor.workspaceId(), payment), invoice, 5_000);
		UUID confirmed = data.manualMatch(actor.workspaceId(), payment, UUID.randomUUID());

		assertThatThrownBy(() -> imports.undo(actor, importId)).isInstanceOf(ConflictException.class);
		assertThat(count("payment_match")).isEqualTo(2);

		jdbc.sql("UPDATE payment_match SET status = 'REVERSED' WHERE id = ?").param(confirmed).update();
		imports.undo(actor, importId);
		assertThat(count("payment_match")).isZero();
		assertThat(count("invoice")).isEqualTo(1);
	}

	@Test
	void undoingInvoicesClearsTheirSuggestions() {
		UUID importId = imports.importInvoices(actor, "invoices.csv", Csv.invoices(INVOICE)).importId();
		UUID invoice = jdbc.sql("SELECT id FROM invoice WHERE import_batch_id = ?")
			.param(importId)
			.query(UUID.class)
			.single();
		UUID payment = data.payment(actor.workspaceId(), 50_000);
		data.allocation(actor.workspaceId(), data.suggestion(actor.workspaceId(), payment), invoice, 50_000);

		imports.undo(actor, importId);

		assertThat(count("payment_match")).isZero();
		assertThat(count("invoice")).isZero();
		assertThat(count("bank_transaction")).isEqualTo(1);
	}

	@Test
	void undoIsRefusedWhileMoneyIsExplained() {
		UUID importId = imports.importBankTransactions(actor, "bank.csv", Csv.bankTransactions(PAYMENT)).importId();
		data.explanation(actor.workspaceId(), onlyPayment(), 5_000);

		assertThatThrownBy(() -> imports.undo(actor, importId)).isInstanceOf(ConflictException.class);
	}

	@Test
	void anImportCanBeUndoneOnceAndOnlyByItsOwnWorkspace() {
		UUID importId = imports.importBankTransactions(actor, "bank.csv", Csv.bankTransactions(PAYMENT)).importId();
		Actor other = data.actor();

		assertThatThrownBy(() -> imports.undo(other, importId)).isInstanceOf(NotFoundException.class);
		imports.undo(actor, importId);
		assertThatThrownBy(() -> imports.undo(actor, importId)).isInstanceOf(ConflictException.class);
	}

	private UUID onlyPayment() {
		return jdbc.sql("SELECT id FROM bank_transaction WHERE workspace_id = ?")
			.param(actor.workspaceId())
			.query(UUID.class)
			.single();
	}

	private int count(String table) {
		return jdbc.sql("SELECT count(*) FROM " + table + " WHERE workspace_id = ?")
			.param(actor.workspaceId())
			.query(Integer.class)
			.single();
	}

	private List<String> history() {
		return jdbc.sql("SELECT action FROM audit_event WHERE workspace_id = ? ORDER BY id")
			.param(actor.workspaceId())
			.query(String.class)
			.list();
	}

}
