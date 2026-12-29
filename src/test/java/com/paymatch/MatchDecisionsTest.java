package com.paymatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.paymatch.error.ConflictException;
import com.paymatch.error.InvalidRequestException;
import com.paymatch.error.NotFoundException;
import com.paymatch.identity.Actor;
import com.paymatch.matching.ExplanationCategory;
import com.paymatch.matching.ManualMatch;
import com.paymatch.matching.MatchResult;
import com.paymatch.matching.MatchStatus;
import com.paymatch.overview.Totals;

class MatchDecisionsTest extends DecisionTest {

	private static final Totals UNTOUCHED = new Totals(204_000, 0, 0, 204_000, 268_000);

	@Test
	void theSampleEndsWithTheExpectedTotals() {
		assertThat(totals()).isEqualTo(UNTOUCHED);

		assertThat(decisions.confirmStrong(actor)).isEqualTo(1);
		decisions.confirm(actor, books.suggestion("INV-002"));
		decisions.confirm(actor, books.suggestion("INV-003"));
		decisions.confirm(actor, books.suggestion("INV-006"));
		decisions.confirm(actor, books.suggestion("INV-004"));

		Totals expected = new Totals(204_000, 193_000, 0, 11_000, 75_000);
		assertThat(totals()).isEqualTo(expected);
		assertThat(books.countMatches("SUGGESTED")).isZero();

		assertThat(imports.importBankTransactions(actor, "bank.csv", Csv.sampleBankTransactions()).skipped())
			.hasSize(7);
		assertThat(totals()).isEqualTo(expected);

		explanations.explain(actor, books.payment("TRANSFER INV-003"), ExplanationCategory.CUSTOMER_CREDIT, "Overpaid");
		explanations.explain(actor, books.payment("CASH DEPOSIT"), ExplanationCategory.CASH_SALE, "Weekend stall");
		assertThat(totals()).isEqualTo(new Totals(204_000, 193_000, 11_000, 0, 75_000));
	}

	@Test
	void confirmingTwiceChangesTheTotalsOnce() {
		UUID match = books.suggestion("INV-001");

		MatchResult first = decisions.confirm(actor, match);
		MatchResult second = decisions.confirm(actor, match);

		assertThat(second).isEqualTo(first).isEqualTo(new MatchResult(match, MatchStatus.CONFIRMED));
		assertThat(totals().matchedMinor()).isEqualTo(50_000);
		assertThat(books.history()).containsOnlyOnce("MATCH_CONFIRMED");
	}

	@Test
	void choosingOneInvoiceClosesTheOtherSuggestion() {
		UUID other = books.suggestion("INV-005");

		decisions.confirm(actor, books.suggestion("INV-004"));

		assertThat(books.status(other)).isEqualTo("SUPERSEDED");
		assertThatThrownBy(() -> decisions.confirm(actor, other)).isInstanceOf(ConflictException.class);
	}

	@Test
	void reversingRestoresTheEarlierAmounts() {
		UUID match = books.suggestion("INV-002");
		decisions.confirm(actor, match);

		decisions.reverse(actor, match);
		decisions.reverse(actor, match);

		assertThat(totals()).isEqualTo(UNTOUCHED);
		assertThat(books.history()).endsWith("MATCH_CONFIRMED", "MATCH_REVERSED");
		assertThatThrownBy(() -> decisions.confirm(actor, match)).isInstanceOf(ConflictException.class);
		assertThat(books.suggestion("INV-002")).isNotEqualTo(match);
	}

	@Test
	void aRejectedMatchDoesNotComeBack() {
		UUID match = books.suggestion("INV-001");

		decisions.reject(actor, match);
		imports.importBankTransactions(actor, "bank.csv", Csv.sampleBankTransactions());

		assertThat(totals()).isEqualTo(UNTOUCHED);
		assertThat(books.status(match)).isEqualTo("REJECTED");
		assertThat(books.countMatches("SUGGESTED")).isEqualTo(5);
		assertThatThrownBy(() -> decisions.reverse(actor, match)).isInstanceOf(ConflictException.class);
	}

	@Test
	void anotherSuggestionIsUpdatedWhenAnInvoiceIsPartlyPaid() {
		imports.importBankTransactions(actor, "more.csv",
				Csv.bankTransactions("2027-01-26,SECOND PAYMENT,INV-002,600.00,"));
		UUID later = matchFor("SECOND PAYMENT INV-002");

		decisions.confirm(actor, matchFor("BINA JAYA INV-002"));
		assertThat(books.status(later)).isEqualTo("SUPERSEDED");
		decisions.confirm(actor, matchFor("SECOND PAYMENT INV-002"));

		assertThat(totals().owedMinor()).isEqualTo(268_000 - 120_000);
		assertThat(totals().matchedMinor()).isEqualTo(120_000);
	}

	@Test
	void strongMatchesForTheSameInvoiceDoNotOverpayIt() {
		imports.importBankTransactions(actor, "more.csv",
				Csv.bankTransactions("2027-01-26,PAID AGAIN,INV-001,500.00,"));

		assertThat(decisions.confirmStrong(actor)).isEqualTo(1);

		assertThat(totals().matchedMinor()).isEqualTo(50_000);
	}

	@Test
	void onePaymentCanBeSplitByHand() {
		Map<UUID, Long> split = Map.of(books.invoice("INV-004"), 20_000L, books.invoice("INV-005"), 5_000L);

		MatchResult result = decisions.matchByHand(actor,
				new ManualMatch(UUID.randomUUID(), books.payment("TRANSFER"), split));

		assertThat(result.status()).isEqualTo(MatchStatus.CONFIRMED);
		assertThat(totals()).isEqualTo(new Totals(204_000, 25_000, 0, 179_000, 243_000));
		decisions.reverse(actor, result.matchId());
		assertThat(totals()).isEqualTo(UNTOUCHED);
	}

	@Test
	void aDoubleClickCreatesOneManualMatch() {
		UUID payment = books.payment("CASH DEPOSIT");
		UUID invoice = books.invoice("INV-005");
		ManualMatch request = new ManualMatch(UUID.randomUUID(), payment, Map.of(invoice, 9_000L));

		assertThat(decisions.matchByHand(actor, request)).isEqualTo(decisions.matchByHand(actor, request));

		assertThat(totals().matchedMinor()).isEqualTo(9_000);
		assertThatThrownBy(() -> decisions.matchByHand(actor,
				new ManualMatch(request.requestId(), payment, Map.of(invoice, 1L))))
			.isInstanceOf(ConflictException.class);
	}

	@Test
	void impossibleManualMatchesAreRefused() {
		UUID payment = books.payment("CASH DEPOSIT");
		UUID invoice = books.invoice("INV-005");

		assertRefused(ConflictException.class, payment, Map.of(invoice, 9_001L));
		assertRefused(ConflictException.class, books.payment("BINA JAYA INV-002"), Map.of(invoice, 25_001L));
		assertRefused(ConflictException.class, books.payment("BANK FEE"), Map.of(invoice, 100L));
		assertRefused(InvalidRequestException.class, payment, Map.of(invoice, 0L));
		assertRefused(InvalidRequestException.class, payment, Map.of(invoice, -5L));
		assertRefused(InvalidRequestException.class, payment, Map.of());
		assertRefused(NotFoundException.class, payment, Map.of(UUID.randomUUID(), 100L));
		assertThat(totals()).isEqualTo(UNTOUCHED);
	}

	@Test
	void anotherWorkspaceCannotDecideOrLinkToThisOne() {
		Actor stranger = data.actor();
		UUID suggestion = books.suggestion("INV-001");
		UUID confirmed = decisions.confirm(actor, books.suggestion("INV-006")).matchId();

		assertThatThrownBy(() -> decisions.confirm(stranger, suggestion)).isInstanceOf(NotFoundException.class);
		assertThatThrownBy(() -> decisions.reject(stranger, suggestion)).isInstanceOf(NotFoundException.class);
		assertThatThrownBy(() -> decisions.reverse(stranger, confirmed)).isInstanceOf(NotFoundException.class);
		UUID theirInvoice = data.invoice(stranger.workspaceId(), "INV-900", 9_000);
		assertRefused(NotFoundException.class, books.payment("CASH DEPOSIT"), Map.of(theirInvoice, 9_000L));
		assertThat(totals().matchedMinor()).isEqualTo(18_000);
		assertThat(overview.totals(stranger).matchedMinor()).isZero();
	}

	@Test
	void aConfirmedImportCannotBeUndoneUntilItIsReversed() {
		UUID importId = jdbc.sql("SELECT id FROM import_batch WHERE workspace_id = ? AND type = 'BANK_TRANSACTIONS'")
			.param(actor.workspaceId())
			.query(UUID.class)
			.single();
		UUID match = decisions.confirm(actor, books.suggestion("INV-001")).matchId();

		assertThatThrownBy(() -> imports.undo(actor, importId)).isInstanceOf(ConflictException.class);
		decisions.reverse(actor, match);
		imports.undo(actor, importId);

		assertThat(totals()).isEqualTo(new Totals(0, 0, 0, 0, 268_000));
		assertThat(books.history()).endsWith("MATCH_CONFIRMED", "MATCH_REVERSED", "IMPORT_UNDONE");
	}

	private UUID matchFor(String paymentText) {
		return jdbc.sql("SELECT id FROM payment_match WHERE bank_transaction_id = ? AND status = 'SUGGESTED'")
			.param(books.payment(paymentText))
			.query(UUID.class)
			.single();
	}

	private void assertRefused(Class<? extends Throwable> error, UUID payment, Map<UUID, Long> amounts) {
		assertThatThrownBy(() -> decisions.matchByHand(actor, new ManualMatch(UUID.randomUUID(), payment, amounts)))
			.isInstanceOf(error);
	}

}
