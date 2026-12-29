package com.paymatch.matching;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class MatchingRulesTest {

	private static final LocalDate ISSUED = LocalDate.of(2027, 1, 10);

	private final OpenInvoice first = invoice("INV-1", "Kedai Aman", 50_000);

	private final OpenInvoice second = invoice("INV-2", "Bina Jaya Sdn. Bhd.", 30_000);

	@Test
	void rule1InvoiceNumberAndExactAmount() {
		assertThat(suggest(payment("TRANSFER INV-1", 50_000), first, second)).singleElement().satisfies(match -> {
			assertThat(match.rule()).isEqualTo(1);
			assertThat(match.confidence()).isEqualTo(Confidence.STRONG);
			assertThat(match.allocations()).isEqualTo(Map.of(first.id(), 50_000L));
		});
	}

	@Test
	void rule1OnePaymentForTwoInvoices() {
		assertThat(suggest(payment("INV-1/INV-2", 80_000), first, second)).singleElement().satisfies(match -> {
			assertThat(match.rule()).isEqualTo(1);
			assertThat(match.allocations()).isEqualTo(Map.of(first.id(), 50_000L, second.id(), 30_000L));
		});
	}

	@Test
	void rule2PartialPayment() {
		assertThat(suggest(payment("INV-1", 20_000), first)).singleElement().satisfies(match -> {
			assertThat(match.rule()).isEqualTo(2);
			assertThat(match.confidence()).isEqualTo(Confidence.LIKELY);
			assertThat(match.reason()).isEqualTo("Names INV-1, but RM300.00 would still be owed");
			assertThat(match.allocations()).isEqualTo(Map.of(first.id(), 20_000L));
		});
	}

	@Test
	void rule2OverpaymentLeavesTheExtraMoneyUnmatched() {
		assertThat(suggest(payment("INV-1", 52_000), first)).singleElement().satisfies(match -> {
			assertThat(match.rule()).isEqualTo(2);
			assertThat(match.reason()).isEqualTo("Names INV-1, but pays RM20.00 more than is owed");
			assertThat(match.allocations()).isEqualTo(Map.of(first.id(), 50_000L));
		});
	}

	@Test
	void rule2PaysTheEarliestDueInvoiceFirst() {
		OpenInvoice dueLater = new OpenInvoice(UUID.randomUUID(), "INV-7", "Mei", ISSUED, ISSUED.plusDays(30), 50_000);
		OpenInvoice dueSooner = new OpenInvoice(UUID.randomUUID(), "INV-8", "Mei", ISSUED, ISSUED.plusDays(5), 50_000);

		assertThat(suggest(payment("INV-7 INV-8", 60_000), dueLater, dueSooner)).singleElement()
			.satisfies(match -> assertThat(match.allocations())
				.isEqualTo(Map.of(dueSooner.id(), 50_000L, dueLater.id(), 10_000L)));
	}

	@ParameterizedTest
	@ValueSource(strings = { "INV-10", "XINV-1", "INV-12 INV-13", "INV 11" })
	void invoiceNumbersMatchAsWholeWordsOnly(String text) {
		assertThat(suggest(payment(text, 12_345), first)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "inv-1", "INV 1", "PAY:INV-1.", "IBG*INV-1*KEDAI" })
	void invoiceNumbersAreFoundDespiteBankFormatting(String text) {
		assertThat(suggest(payment(text, 50_000), first)).extracting(Suggestion::rule).containsExactly(1);
	}

	@ParameterizedTest
	@ValueSource(strings = { "BINA JAYA TRANSFER", "FROM BINA JAYA SDN BHD", "bina-jaya" })
	void rule3CustomerNameAndExactAmount(String text) {
		assertThat(suggest(payment(text, 30_000), first, second)).singleElement().satisfies(match -> {
			assertThat(match.rule()).isEqualTo(3);
			assertThat(match.allocations()).isEqualTo(Map.of(second.id(), 30_000L));
		});
	}

	@Test
	void rule3NeedsExactlyOneFittingInvoice() {
		OpenInvoice twin = invoice("INV-3", "Kedai Aman", 50_000);

		assertThat(suggest(payment("KEDAI AMAN", 50_000), first, twin)).extracting(Suggestion::rule)
			.containsExactly(4, 4);
	}

	@Test
	void rule4ListsEveryInvoiceWithTheSameAmount() {
		OpenInvoice sameAmount = invoice("INV-3", "Mei Trading", 50_000);

		assertThat(suggest(payment("TRANSFER", 50_000), first, second, sameAmount)).hasSize(2)
			.allSatisfy(match -> assertThat(match.confidence()).isEqualTo(Confidence.POSSIBLE))
			.extracting(Suggestion::allocations)
			.containsExactly(Map.of(first.id(), 50_000L), Map.of(sameAmount.id(), 50_000L));
	}

	@Test
	void rule4GivesUpWhenTooManyInvoicesFit() {
		OpenInvoice[] many = IntStream.rangeClosed(0, MatchingRules.MAX_POSSIBLE)
			.mapToObj(i -> invoice("SUB-" + i, "Member " + i, 5_000))
			.toArray(OpenInvoice[]::new);

		assertThat(suggest(payment("TRANSFER", 5_000), many)).isEmpty();
	}

	@ParameterizedTest
	@CsvSource({ "-8, 0", "-7, 1", "0, 1", "120, 1", "121, 0" })
	void amountOnlyCountsNearTheIssueDate(int daysAfterIssue, int suggestions) {
		OpenPayment payment = new OpenPayment(UUID.randomUUID(), ISSUED.plusDays(daysAfterIssue), "TRANSFER", "",
				50_000);

		assertThat(suggest(payment, first)).hasSize(suggestions);
	}

	@Test
	void aRejectedCombinationIsNotSuggestedAgainByAnyRule() {
		OpenPayment payment = payment("KEDAI AMAN INV-1", 50_000);
		OpenInvoice sameAmount = invoice("INV-3", "Mei Trading", 50_000);
		Set<Suggestion.Combination> rejected = Set.of(new Suggestion.Combination(payment.id(), Set.of(first.id())));

		assertThat(new MatchingRules(List.of(first, sameAmount), rejected).suggest(payment)).singleElement()
			.satisfies(match -> assertThat(match.allocations()).containsOnlyKeys(sameAmount.id()));
	}

	@Test
	void unknownMoneyGetsNoSuggestion() {
		assertThat(suggest(payment("CASH DEPOSIT", 9_000), first, second)).isEmpty();
	}

	private static List<Suggestion> suggest(OpenPayment payment, OpenInvoice... invoices) {
		return new MatchingRules(List.of(invoices), Set.of()).suggest(payment);
	}

	private static OpenPayment payment(String description, long amount) {
		return new OpenPayment(UUID.randomUUID(), ISSUED.plusDays(5), description, "", amount);
	}

	private static OpenInvoice invoice(String number, String customer, long owed) {
		return new OpenInvoice(UUID.randomUUID(), number, customer, ISSUED, ISSUED.plusDays(30), owed);
	}

}
