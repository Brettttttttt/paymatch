package com.paymatch;

import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class LedgerSchemaTest extends DatabaseTest {

	@Test
	void invoiceCannotBeOverpaid() {
		UUID invoice = data.invoice(data.workspace(), "INV-001", 50_000);

		assertViolates("invoice_not_overpaid",
				() -> jdbc.sql("UPDATE invoice SET allocated_minor = 50001 WHERE id = ?").param(invoice).update());
	}

	@Test
	void invoiceNumberIsUniqueInsideAWorkspace() {
		UUID workspace = data.workspace();
		data.invoice(workspace, "INV-001", 50_000);

		assertViolates("invoice_number_key", () -> data.invoice(workspace, "INV-001", 60_000));
	}

	@Test
	void twoWorkspacesCanUseTheSameInvoiceNumber() {
		data.invoice(data.workspace(), "INV-001", 50_000);

		assertThatCode(() -> data.invoice(data.workspace(), "INV-001", 50_000)).doesNotThrowAnyException();
	}

	@Test
	void voidingAnInvoiceFreesItsNumber() {
		UUID workspace = data.workspace();
		UUID wrong = data.invoice(workspace, "INV-001", 50_000);
		jdbc.sql("UPDATE invoice SET voided_at = now(), void_reason = 'Wrong amount' WHERE id = ?")
			.param(wrong)
			.update();

		assertThatCode(() -> data.invoice(workspace, "INV-001", 60_000)).doesNotThrowAnyException();
	}

	@Test
	void partlyPaidInvoiceCannotBeVoided() {
		UUID invoice = data.invoice(data.workspace(), "INV-001", 50_000);
		jdbc.sql("UPDATE invoice SET allocated_minor = 100 WHERE id = ?").param(invoice).update();

		assertViolates("invoice_void_only_unpaid",
				() -> jdbc.sql("UPDATE invoice SET voided_at = now(), void_reason = 'Mistake' WHERE id = ?")
					.param(invoice)
					.update());
	}

	@Test
	void sameBankRowCannotBeStoredTwice() {
		UUID workspace = data.workspace();
		data.bankTransaction(workspace, "IN", 5_000, "same-row", 1);

		assertViolates("bank_transaction_no_duplicates",
				() -> data.bankTransaction(workspace, "IN", 5_000, "same-row", 1));
	}

	@Test
	void secondGenuineIdenticalPaymentIsKept() {
		UUID workspace = data.workspace();
		data.bankTransaction(workspace, "IN", 5_000, "same-row", 1);

		assertThatCode(() -> data.bankTransaction(workspace, "IN", 5_000, "same-row", 2)).doesNotThrowAnyException();
	}

	@Test
	void matchedAndExplainedMoneyCannotExceedThePayment() {
		UUID payment = data.payment(data.workspace(), 9_000);

		assertViolates("bank_transaction_not_overused", () -> jdbc
			.sql("UPDATE bank_transaction SET allocated_minor = 5000, explained_minor = 4001 WHERE id = ?")
			.param(payment)
			.update());
	}

	@Test
	void outgoingMoneyCannotBeMatched() {
		UUID fee = data.bankTransaction(data.workspace(), "OUT", 4_500, "bank-fee", 1);

		assertViolates("bank_transaction_only_incoming_used",
				() -> jdbc.sql("UPDATE bank_transaction SET allocated_minor = 1 WHERE id = ?").param(fee).update());
	}

}
