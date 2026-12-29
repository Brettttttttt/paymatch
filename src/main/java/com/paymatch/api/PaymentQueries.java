package com.paymatch.api;

import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.paymatch.identity.Actor;
import com.paymatch.ledger.Direction;
import com.paymatch.matching.Confidence;

@Repository
class PaymentQueries {

	private final JdbcClient jdbc;

	PaymentQueries(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** NEEDS_REVIEW means money is left that is neither matched nor explained. */
	enum PaymentFilter {

		ALL, NEEDS_REVIEW

	}

	record PaymentView(UUID id, LocalDate bookedOn, String description, String reference, Direction direction,
			long amountMinor, long matchedMinor, long explainedMinor, long leftMinor,
			List<SuggestionView> suggestions) {
	}

	record SuggestionView(UUID matchId, Confidence confidence, String reason, List<AllocationView> allocations) {
	}

	record AllocationView(UUID invoiceId, String invoiceNumber, String customerName, long owedMinor,
			long amountMinor) {
	}

	private record PaymentRow(UUID id, LocalDate bookedOn, String description, String reference, Direction direction,
			long amountMinor, long matchedMinor, long explainedMinor, long leftMinor) {
	}

	/** Both queries see the same moment, so a payment never appears with another moment's suggestions. */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public List<PaymentView> find(Actor actor, PaymentFilter filter, int limit, int offset) {
		List<PaymentRow> rows = jdbc.sql("""
				SELECT * FROM (
				    SELECT id, booked_on, description, reference, direction, amount_minor,
				           allocated_minor AS matched_minor, explained_minor,
				           CASE direction WHEN 'IN' THEN amount_minor - allocated_minor - explained_minor ELSE 0 END
				               AS left_minor
				    FROM bank_transaction WHERE workspace_id = :workspace
				) t
				WHERE :filter = 'ALL' OR left_minor > 0
				ORDER BY booked_on, id LIMIT :limit OFFSET :offset""")
			.param("workspace", actor.workspaceId())
			.param("filter", filter.name())
			.param("limit", limit)
			.param("offset", offset)
			.query(PaymentRow.class)
			.list();
		Map<UUID, List<SuggestionView>> suggestions = suggestions(actor, rows.stream().map(PaymentRow::id).toList());
		return rows.stream()
			.map(row -> new PaymentView(row.id(), row.bookedOn(), row.description(), row.reference(), row.direction(),
					row.amountMinor(), row.matchedMinor(), row.explainedMinor(), row.leftMinor(),
					suggestions.getOrDefault(row.id(), List.of())))
			.toList();
	}

	private Map<UUID, List<SuggestionView>> suggestions(Actor actor, List<UUID> paymentIds) {
		Map<UUID, List<SuggestionView>> byPayment = new HashMap<>();
		if (paymentIds.isEmpty()) {
			return byPayment;
		}
		Map<UUID, SuggestionView> byMatch = new LinkedHashMap<>();
		jdbc.sql("""
				SELECT m.id, m.bank_transaction_id, m.confidence, m.reason, i.id AS invoice_id, i.invoice_number,
				       i.customer_name, i.amount_minor - i.allocated_minor AS owed_minor, a.amount_minor
				FROM payment_match m
				JOIN match_allocation a ON a.payment_match_id = m.id
				JOIN invoice i ON i.id = a.invoice_id
				WHERE m.workspace_id = :workspace AND m.status = 'SUGGESTED' AND m.bank_transaction_id IN (:payments)
				ORDER BY i.due_date, i.invoice_number, m.id""")
			.param("workspace", actor.workspaceId())
			.param("payments", paymentIds)
			.query((ResultSet row) -> {
				UUID matchId = row.getObject("id", UUID.class);
				SuggestionView suggestion = byMatch.get(matchId);
				if (suggestion == null) {
					suggestion = new SuggestionView(matchId, Confidence.valueOf(row.getString("confidence")),
							row.getString("reason"), new ArrayList<>());
					byMatch.put(matchId, suggestion);
					byPayment.computeIfAbsent(row.getObject("bank_transaction_id", UUID.class),
							id -> new ArrayList<>())
						.add(suggestion);
				}
				suggestion.allocations()
					.add(new AllocationView(row.getObject("invoice_id", UUID.class), row.getString("invoice_number"),
							row.getString("customer_name"), row.getLong("owed_minor"), row.getLong("amount_minor")));
			});
		return byPayment;
	}

}
