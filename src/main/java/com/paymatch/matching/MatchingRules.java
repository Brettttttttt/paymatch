package com.paymatch.matching;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.paymatch.ledger.Money;
import com.paymatch.matching.Suggestion.Combination;

/** Suggests which invoices a payment belongs to. The first rule that applies wins, and each one says why. */
class MatchingRules {

	/** Beyond this, "same amount" says nothing useful and a person should match the payment by hand. */
	static final int MAX_POSSIBLE = 10;

	private static final int DAYS_BEFORE_ISSUE = 7;

	private static final int DAYS_AFTER_ISSUE = 120;

	private static final Comparator<OpenInvoice> EARLIEST_DUE = Comparator.comparing(OpenInvoice::dueDate)
		.thenComparing(OpenInvoice::number);

	private final PhraseIndex<OpenInvoice> byNumber = new PhraseIndex<>();

	private final PhraseIndex<OpenInvoice> byCustomer = new PhraseIndex<>();

	private final Map<Long, List<OpenInvoice>> byAmount = new HashMap<>();

	private final Set<Combination> rejected;

	MatchingRules(List<OpenInvoice> invoices, Set<Combination> rejected) {
		this.rejected = rejected;
		for (OpenInvoice invoice : invoices) {
			byNumber.add(PhraseIndex.words(invoice.number()), invoice);
			byCustomer.add(customerWords(invoice.customerName()), invoice);
			byAmount.computeIfAbsent(invoice.owedMinor(), amount -> new ArrayList<>()).add(invoice);
		}
	}

	List<Suggestion> suggest(OpenPayment payment) {
		List<OpenInvoice> named = byNumber.findIn(payment.text()).stream().sorted(EARLIEST_DUE).toList();
		if (!named.isEmpty()) {
			Suggestion suggestion = byInvoiceNumber(payment, named);
			if (isNew(suggestion)) {
				return List.of(suggestion);
			}
		}

		List<OpenInvoice> sameCustomer = byCustomer.findIn(payment.text())
			.stream()
			.filter(invoice -> invoice.owedMinor() == payment.leftMinor() && isNearInTime(payment, invoice))
			.limit(2)
			.toList();
		if (sameCustomer.size() == 1) {
			OpenInvoice invoice = sameCustomer.getFirst();
			Suggestion suggestion = new Suggestion(payment.id(), 3, Confidence.LIKELY,
					"Names " + invoice.customerName() + ", and the amount equals what is owed on " + invoice.number(),
					Map.of(invoice.id(), payment.leftMinor()));
			if (isNew(suggestion)) {
				return List.of(suggestion);
			}
		}

		List<OpenInvoice> sameAmount = byAmount.getOrDefault(payment.leftMinor(), List.of())
			.stream()
			.filter(invoice -> isNearInTime(payment, invoice))
			.limit(MAX_POSSIBLE + 1)
			.toList();
		if (sameAmount.size() > MAX_POSSIBLE) {
			return List.of();
		}
		return sameAmount.stream()
			.sorted(EARLIEST_DUE)
			.map(invoice -> new Suggestion(payment.id(), 4, Confidence.POSSIBLE,
					"Only the amount matches " + invoice.number(), Map.of(invoice.id(), payment.leftMinor())))
			.filter(this::isNew)
			.toList();
	}

	private static Suggestion byInvoiceNumber(OpenPayment payment, List<OpenInvoice> invoices) {
		String numbers = invoices.stream().map(OpenInvoice::number).collect(Collectors.joining(" and "));
		long owed = invoices.stream().mapToLong(OpenInvoice::owedMinor).sum();
		long paid = payment.leftMinor();
		if (paid == owed) {
			return new Suggestion(payment.id(), 1, Confidence.STRONG,
					"Names " + numbers + ", and the amount equals what is owed", allocate(paid, invoices));
		}
		String difference = paid < owed ? Money.format(owed - paid) + " would still be owed"
				: "pays " + Money.format(paid - owed) + " more than is owed";
		return new Suggestion(payment.id(), 2, Confidence.LIKELY, "Names " + numbers + ", but " + difference,
				allocate(paid, invoices));
	}

	/** Pays the invoices in the order given until the money runs out. */
	private static Map<UUID, Long> allocate(long amount, List<OpenInvoice> invoices) {
		Map<UUID, Long> allocations = new LinkedHashMap<>();
		long left = amount;
		for (OpenInvoice invoice : invoices) {
			long part = Math.min(left, invoice.owedMinor());
			if (part > 0) {
				allocations.put(invoice.id(), part);
				left -= part;
			}
		}
		return allocations;
	}

	private boolean isNew(Suggestion suggestion) {
		return !rejected.contains(suggestion.combination());
	}

	private static boolean isNearInTime(OpenPayment payment, OpenInvoice invoice) {
		return !payment.bookedOn().isBefore(invoice.issueDate().minusDays(DAYS_BEFORE_ISSUE))
				&& !payment.bookedOn().isAfter(invoice.issueDate().plusDays(DAYS_AFTER_ISSUE));
	}

	/** Leaves out SDN BHD, because banks often shorten or drop it. */
	private static List<String> customerWords(String name) {
		return PhraseIndex.words(name).stream().filter(word -> !word.equals("SDN") && !word.equals("BHD")).toList();
	}

}
