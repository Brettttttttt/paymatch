package com.paymatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import com.paymatch.error.ConflictException;

class ConcurrencyTest extends DecisionTest {

	@Test
	void confirmingOneMatchFiftyTimesAtOnceCountsItOnce() throws Exception {
		UUID match = books.suggestion("INV-002");
		Callable<Object> confirm = () -> decisions.confirm(actor, match);

		List<Object> results = runTogether(IntStream.range(0, 50).mapToObj(i -> confirm).toList());

		assertThat(results).hasSize(50).allMatch(results.getFirst()::equals);
		assertThat(totals().matchedMinor()).isEqualTo(70_000);
		assertThat(books.history()).containsOnlyOnce("MATCH_CONFIRMED");
	}

	@RepeatedTest(5)
	void twoPeopleCannotPayTheSameInvoiceTwice() throws Exception {
		imports.importBankTransactions(actor, "more.csv",
				Csv.bankTransactions("2027-01-26,PAID AGAIN,INV-001,500.00,"));
		List<UUID> matches = jdbc
			.sql("SELECT id FROM payment_match WHERE workspace_id = ? AND rule_code = 1 AND status = 'SUGGESTED'")
			.param(actor.workspaceId())
			.query(UUID.class)
			.list();
		assertThat(matches).hasSize(2);

		List<Object> results = runTogether(
				matches.stream().<Callable<Object>>map(match -> () -> decisions.confirm(actor, match)).toList());

		assertThat(results).filteredOn(ConflictException.class::isInstance).hasSize(1);
		assertThat(totals().matchedMinor()).isEqualTo(50_000);
	}

	@Test
	void importingTheSameFileAtTheSameMomentAddsItOnce() throws Exception {
		byte[] file = Csv.bankTransactions("2027-02-01,NEW MONEY,,10.00,", "2027-02-01,NEW MONEY,,10.00,");
		Callable<Object> upload = () -> imports.importBankTransactions(actor, "same.csv", file).rowsAdded();

		List<Object> results = runTogether(IntStream.range(0, 8).mapToObj(i -> upload).toList());

		assertThat(results).containsOnlyOnce(2).containsOnly(2, 0);
		assertThat(totals().receivedMinor()).isEqualTo(204_000 + 2_000);
	}

	@Test
	void aFailureHalfwayChangesNothing() {
		UUID match = books.suggestion("INV-001");
		jdbc.sql("""
				CREATE FUNCTION fail_on_purpose() RETURNS trigger LANGUAGE plpgsql
				AS $$ BEGIN RAISE EXCEPTION 'failed on purpose'; END $$""").update();
		// Suggestions are refreshed last, after the amounts, the match, and the history are written.
		jdbc.sql("CREATE TRIGGER fail_on_purpose BEFORE UPDATE ON payment_match FOR EACH ROW "
				+ "WHEN (NEW.status = 'SUPERSEDED' AND NEW.workspace_id = '" + actor.workspaceId()
				+ "') EXECUTE FUNCTION fail_on_purpose()")
			.update();
		imports.importBankTransactions(actor, "more.csv",
				Csv.bankTransactions("2027-01-26,PAID AGAIN,INV-001,500.00,"));
		var before = totals();
		var historyBefore = books.history();
		try {
			assertThatThrownBy(() -> decisions.confirm(actor, match)).hasMessageContaining("failed on purpose");

			assertThat(totals()).isEqualTo(before);
			assertThat(books.status(match)).isEqualTo("SUGGESTED");
			assertThat(books.history()).isEqualTo(historyBefore);
		}
		finally {
			jdbc.sql("DROP TRIGGER fail_on_purpose ON payment_match").update();
			jdbc.sql("DROP FUNCTION fail_on_purpose()").update();
		}
	}

	/** Starts every task at the same moment and returns each result, or the exception it ended with. */
	private static List<Object> runTogether(List<Callable<Object>> tasks) throws InterruptedException {
		CountDownLatch start = new CountDownLatch(1);
		List<Object> results = new ArrayList<>();
		try (ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor()) {
			List<Future<Object>> futures = tasks.stream().map(task -> threads.submit(() -> {
				start.await();
				return task.call();
			})).toList();
			start.countDown();
			for (Future<Object> future : futures) {
				try {
					results.add(future.get());
				}
				catch (ExecutionException ex) {
					results.add(ex.getCause());
				}
			}
		}
		return results;
	}

}
