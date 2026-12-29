package com.paymatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.paymatch.error.ConflictException;
import com.paymatch.error.InvalidRequestException;
import com.paymatch.error.NotFoundException;
import com.paymatch.identity.Actor;
import com.paymatch.matching.ExplanationCategory;
import com.paymatch.overview.Difference;

class ExplanationsAndVoidingTest extends DecisionTest {

	@Test
	void explainingAPaymentClosesItsSuggestionsUntilReversed() {
		UUID suggestion = books.suggestion("INV-006");
		UUID explanation = explanations.explain(actor, books.payment("SINAR CAFE TRANSFER"),
				ExplanationCategory.OWNER_MONEY, "Loan from owner");

		assertThat(books.status(suggestion)).isEqualTo("SUPERSEDED");
		assertThat(totals().explainedMinor()).isEqualTo(18_000);

		explanations.reverse(actor, explanation);
		explanations.reverse(actor, explanation);

		assertThat(totals().explainedMinor()).isZero();
		assertThat(books.suggestion("INV-006")).isNotNull();
		assertThat(books.history()).endsWith("MONEY_EXPLAINED", "EXPLANATION_REVERSED");
	}

	@Test
	void moneyCanOnlyBeExplainedOnceAndOnlyIfItCameIn() {
		UUID deposit = books.payment("CASH DEPOSIT");
		explanations.explain(actor, deposit, ExplanationCategory.CASH_SALE, "Weekend stall");

		assertThatThrownBy(() -> explanations.explain(actor, deposit, ExplanationCategory.OTHER, "Again"))
			.isInstanceOf(ConflictException.class);
		assertThatThrownBy(
				() -> explanations.explain(actor, books.payment("BANK FEE"), ExplanationCategory.OTHER, "Fee"))
			.isInstanceOf(ConflictException.class);
	}

	@Test
	void anExplanationNeedsACategoryAndANote() {
		UUID deposit = books.payment("CASH DEPOSIT");

		assertThatThrownBy(() -> explanations.explain(actor, deposit, null, "Weekend stall"))
			.isInstanceOf(InvalidRequestException.class);
		assertThatThrownBy(() -> explanations.explain(actor, deposit, ExplanationCategory.OTHER, "  "))
			.isInstanceOf(InvalidRequestException.class);
	}

	@Test
	void aVoidedInvoiceIsNoLongerOwedAndItsNumberCanBeUsedAgain() {
		UUID suggestion = books.suggestion("INV-001");

		voiding.voidInvoice(actor, books.invoice("INV-001"), "Wrong amount");

		assertThat(totals().owedMinor()).isEqualTo(268_000 - 50_000);
		assertThat(books.status(suggestion)).isEqualTo("SUPERSEDED");
		imports.importInvoices(actor, "fixed.csv", Csv.invoices("INV-001,Kedai Aman,2027-01-04,2027-02-03,450.00"));
		assertThat(totals().owedMinor()).isEqualTo(268_000 - 5_000);
		assertThat(books.suggestion("INV-001")).isNotEqualTo(suggestion);
	}

	@Test
	void aPaidInvoiceCannotBeVoided() {
		decisions.confirm(actor, books.suggestion("INV-002"));

		assertThatThrownBy(() -> voiding.voidInvoice(actor, books.invoice("INV-002"), "Mistake"))
			.isInstanceOf(ConflictException.class);
		assertThatThrownBy(() -> voiding.voidInvoice(actor, books.invoice("INV-001"), ""))
			.isInstanceOf(InvalidRequestException.class);
	}

	@Test
	void anotherWorkspaceCannotExplainOrVoid() {
		Actor stranger = data.actor();
		UUID explanation = explanations.explain(actor, books.payment("CASH DEPOSIT"), ExplanationCategory.CASH_SALE,
				"Weekend stall");

		assertThatThrownBy(() -> explanations.explain(stranger, books.payment("TRANSFER"), ExplanationCategory.OTHER,
				"Mine"))
			.isInstanceOf(NotFoundException.class);
		assertThatThrownBy(() -> explanations.reverse(stranger, explanation)).isInstanceOf(NotFoundException.class);
		assertThatThrownBy(() -> voiding.voidInvoice(stranger, books.invoice("INV-001"), "Mine"))
			.isInstanceOf(NotFoundException.class);
	}

	@Test
	void checkingTheBooksFindsAWrongTotal() {
		setPaid("INV-005", 100);
		assertThat(overview.checkTheBooks(actor)).containsExactly(new Difference("Paid on invoice INV-005", 100, 0));
		setPaid("INV-005", 0);
	}

	private void setPaid(String invoiceNumber, long amount) {
		jdbc.sql("UPDATE invoice SET allocated_minor = ? WHERE id = ?")
			.params(amount, books.invoice(invoiceNumber))
			.update();
	}

}
