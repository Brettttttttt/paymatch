package com.paymatch;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.paymatch.Browser.Reply;

import tools.jackson.databind.JsonNode;

class ApiTest extends HttpTest {

	private Browser browser;

	private Books books;

	@BeforeEach
	void logIn() {
		Business business = newBusiness();
		browser = business.browser();
		books = new Books(jdbc, business.actor());
	}

	@Test
	void theWholeJobWorksOverHttp() {
		importSample();
		JsonNode review = browser.get("/api/bank-transactions?status=NEEDS_REVIEW").body().path("items");
		assertThat(review.size()).isEqualTo(6);
		JsonNode partial = review.get(1);
		assertThat(partial.path("description").asString()).isEqualTo("BINA JAYA");
		assertThat(partial.path("leftMinor").asLong()).isEqualTo(70_000);
		assertThat(partial.path("suggestions").get(0).path("reason").asString())
			.isEqualTo("Names INV-002, but RM500.00 would still be owed");
		assertThat(partial.path("suggestions").get(0).path("allocations").get(0).path("owedMinor").asLong())
			.isEqualTo(120_000);
		assertThat(review.get(4).path("suggestions").size()).isEqualTo(2);
		assertThat(review.get(5).path("suggestions").size()).isZero();

		assertThat(browser.post("/api/matches/confirm-strong").body().path("confirmed").asInt()).isEqualTo(1);
		String match = partial.path("suggestions").get(0).path("matchId").asString();
		assertThat(browser.post("/api/matches/" + match + "/confirm").body().path("status").asString())
			.isEqualTo("CONFIRMED");
		Reply explained = browser.post("/api/bank-transactions/" + books.payment("CASH DEPOSIT") + "/explain",
				Map.of("category", "CASH_SALE", "note", "Weekend stall"));
		assertThat(explained.status()).isEqualTo(200);

		JsonNode totals = browser.get("/api/overview").body();
		assertThat(totals.path("matchedMinor").asLong()).isEqualTo(120_000);
		assertThat(totals.path("explainedMinor").asLong()).isEqualTo(9_000);
		assertThat(browser.post("/api/overview/check").body().path("differences").size()).isZero();

		JsonNode newest = browser.get("/api/history").body().path("items").get(0);
		assertThat(newest.path("action").asString()).isEqualTo("MONEY_EXPLAINED");
		assertThat(newest.path("details").path("note").asString()).isEqualTo("Weekend stall");
		assertThat(newest.path("reversible").asBoolean()).isTrue();
		browser.post("/api/explanations/" + newest.path("entityId").asString() + "/reverse");
		assertThat(browser.get("/api/history").body().path("items").get(1).path("reversible").asBoolean()).isFalse();
	}

	@Test
	void invoicesCanBeFilteredAndSearched() {
		importSample();
		browser.post("/api/matches/" + books.suggestion("INV-001") + "/confirm");
		browser.post("/api/matches/" + books.suggestion("INV-002") + "/confirm");
		browser.post("/api/invoices/" + books.invoice("INV-005") + "/void", Map.of("reason", "Wrong customer"));

		assertThat(numbers("")).hasSize(6);
		assertThat(numbers("?status=PAID")).containsExactly("INV-001");
		assertThat(numbers("?status=PARTLY_PAID")).containsExactly("INV-002");
		assertThat(numbers("?status=OPEN")).containsExactly("INV-003", "INV-004", "INV-006");
		assertThat(numbers("?status=OWED")).containsExactly("INV-002", "INV-003", "INV-004", "INV-006");
		assertThat(numbers("?status=VOIDED")).containsExactly("INV-005");
		assertThat(numbers("?search=kedai")).containsExactly("INV-001", "INV-003");
		assertThat(numbers("?search=%25")).isEmpty();
	}

	@Test
	void longListsComeInPages() {
		String[] rows = IntStream.range(0, 51)
			.mapToObj(i -> "INV-%03d,Bina,2027-01-04,2027-02-03,5".formatted(i))
			.toArray(String[]::new);
		browser.upload("/api/imports/invoices", "many.csv", Csv.invoices(rows));

		JsonNode first = browser.get("/api/invoices").body();
		JsonNode second = browser.get("/api/invoices?page=1").body();

		assertThat(first.path("items").size()).isEqualTo(50);
		assertThat(first.path("hasMore").asBoolean()).isTrue();
		assertThat(second.path("items").size()).isEqualTo(1);
		assertThat(second.path("hasMore").asBoolean()).isFalse();
	}

	@Test
	void aBadFileListsItsRows() {
		Reply reply = browser.upload("/api/imports/invoices", "bad.csv",
				Csv.invoices("INV-001,Bina,2027-01-04,2027-02-03,free"));

		assertThat(reply.status()).isEqualTo(400);
		assertThat(reply.code()).isEqualTo("INVALID_FILE");
		assertThat(reply.body().path("rowErrors").get(0).path("row").asInt()).isEqualTo(2);
	}

	@Test
	void aFileThatIsTooLargeIsRefusedClearly() {
		Reply reply = browser.upload("/api/imports/invoices", "large.csv", new byte[5 * 1024 * 1024 + 1]);

		assertThat(reply.status()).isEqualTo(400);
		assertThat(reply.body().path("message").asString()).isEqualTo("The file is larger than 5 MB");
	}

	@Test
	void aDecisionThatNoLongerFitsIsAConflict() {
		importSample();
		UUID other = books.suggestion("INV-005");
		browser.post("/api/matches/" + books.suggestion("INV-004") + "/confirm");

		Reply reply = browser.post("/api/matches/" + other + "/confirm");

		assertThat(reply.status()).isEqualTo(409);
		assertThat(reply.code()).isEqualTo("CONFLICT");
	}

	@Test
	void importsAreListedAndCanBeUndone() {
		importSample();
		JsonNode bank = browser.get("/api/imports").body().path("items").get(0);
		assertThat(bank.path("filename").asString()).isEqualTo("bank.csv");
		assertThat(bank.path("rowsAdded").asInt()).isEqualTo(7);

		assertThat(browser.post("/api/imports/" + bank.path("id").asString() + "/undo").status()).isEqualTo(204);

		assertThat(browser.get("/api/imports").body().path("items").get(0).path("undoneAt").isNull()).isFalse();
		assertThat(browser.get("/api/bank-transactions").body().path("items").size()).isZero();
	}

	private void importSample() {
		assertThat(browser.upload("/api/imports/invoices", "invoices.csv", Csv.sampleInvoices()).status())
			.isEqualTo(200);
		assertThat(browser.upload("/api/imports/bank-transactions", "bank.csv", Csv.sampleBankTransactions()).status())
			.isEqualTo(200);
	}

	private List<String> numbers(String query) {
		return browser.get("/api/invoices" + query)
			.body()
			.path("items")
			.valueStream()
			.map(invoice -> invoice.path("number").asString())
			.toList();
	}

}
