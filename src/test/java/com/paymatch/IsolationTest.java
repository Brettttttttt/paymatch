package com.paymatch;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.paymatch.Browser.Reply;
import com.paymatch.matching.ExplanationCategory;
import com.paymatch.matching.Explanations;

import tools.jackson.databind.JsonNode;

/** One business must never see or change another's records, even if it knows their IDs. */
class IsolationTest extends HttpTest {

	@Autowired
	RequestMappingHandlerMapping requestMappingHandlerMapping;

	@Autowired
	Explanations explanations;

	private Business owner;

	private Browser stranger;

	private Books books;

	@BeforeEach
	void twoBusinesses() {
		owner = newBusiness();
		books = new Books(jdbc, owner.actor());
		owner.browser().upload("/api/imports/invoices", "invoices.csv", Csv.sampleInvoices());
		owner.browser().upload("/api/imports/bank-transactions", "bank.csv", Csv.sampleBankTransactions());
		stranger = newBusiness().browser();
	}

	@Test
	void anotherBusinessGetsNotFoundForEveryId() {
		UUID suggested = books.suggestion("INV-002");
		UUID confirmed = books.suggestion("INV-001");
		owner.browser().post("/api/matches/" + confirmed + "/confirm");
		UUID explanation = explanations.explain(owner.actor(), books.payment("CASH DEPOSIT"),
				ExplanationCategory.CASH_SALE, "Weekend stall");
		UUID importId = jdbc.sql("SELECT id FROM import_batch WHERE workspace_id = ? LIMIT 1")
			.param(owner.actor().workspaceId())
			.query(UUID.class)
			.single();
		Map<String, UUID> ids = Map.of("/api/matches/{id}/confirm", suggested, "/api/matches/{id}/reject", suggested,
				"/api/matches/{id}/reverse", confirmed, "/api/invoices/{id}/void", books.invoice("INV-005"),
				"/api/bank-transactions/{id}/explain", books.payment("TRANSFER"), "/api/explanations/{id}/reverse",
				explanation, "/api/imports/{id}/undo", importId);
		assertThat(ids.keySet()).as("every endpoint that takes an ID").isEqualTo(endpointsWithAnId());
		JsonNode totals = owner.browser().get("/api/overview").body();

		ids.forEach((path, id) -> {
			Reply reply = stranger.post(path.replace("{id}", id.toString()),
					Map.of("reason", "Mine", "category", "OTHER", "note", "Mine"));
			assertThat(reply.status()).as(path).isEqualTo(404);
		});

		assertThat(owner.browser().get("/api/overview").body()).isEqualTo(totals);
		assertThat(books.status(suggested)).isEqualTo("SUGGESTED");
	}

	@Test
	void anotherBusinessCannotMatchThesePaymentsOrInvoices() {
		Reply reply = stranger.post("/api/matches",
				Map.of("requestId", UUID.randomUUID(), "paymentId", books.payment("CASH DEPOSIT"), "amounts",
						Map.of(books.invoice("INV-005"), 9_000)));

		assertThat(reply.status()).isEqualTo(404);
	}

	@Test
	void listsShowOnlyTheirOwnBusiness() {
		for (String list : Set.of("/api/invoices", "/api/bank-transactions", "/api/imports", "/api/history")) {
			assertThat(owner.browser().get(list).body().path("items").size()).as(list).isPositive();
			assertThat(stranger.get(list).body().path("items").size()).as(list).isZero();
		}
		assertThat(stranger.get("/api/overview").body().path("receivedMinor").asLong()).isZero();
	}

	private Set<String> endpointsWithAnId() {
		return requestMappingHandlerMapping.getHandlerMethods()
			.keySet()
			.stream()
			.flatMap(mapping -> mapping.getPatternValues().stream())
			.filter(pattern -> pattern.startsWith("/api") && pattern.contains("{"))
			.collect(Collectors.toSet());
	}

}
