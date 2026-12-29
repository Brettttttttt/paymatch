package com.paymatch;

import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class MatchingSchemaTest extends DatabaseTest {

	@Test
	void matchCannotUseAnotherWorkspacesInvoice() {
		UUID mine = data.workspace();
		UUID match = data.suggestion(mine, data.payment(mine, 50_000));
		UUID theirInvoice = data.invoice(data.workspace(), "INV-001", 50_000);

		assertViolates("match_allocation_invoice_fk", () -> data.allocation(mine, match, theirInvoice, 50_000));
	}

	@Test
	void repeatedManualRequestCreatesOneMatch() {
		UUID workspace = data.workspace();
		UUID payment = data.payment(workspace, 50_000);
		UUID requestId = UUID.randomUUID();
		data.manualMatch(workspace, payment, requestId);

		assertViolates("payment_match_request_key", () -> data.manualMatch(workspace, payment, requestId));
	}

	@Test
	void confirmedMatchMustRecordWhoDecided() {
		UUID workspace = data.workspace();
		UUID match = data.suggestion(workspace, data.payment(workspace, 50_000));

		assertViolates("payment_match_decision_recorded",
				() -> jdbc.sql("UPDATE payment_match SET status = 'CONFIRMED' WHERE id = ?").param(match).update());
	}

	@Test
	void paymentHasOnlyOneActiveExplanation() {
		UUID workspace = data.workspace();
		UUID payment = data.payment(workspace, 9_000);
		data.explanation(workspace, payment, 9_000);

		assertViolates("money_explanation_one_active", () -> data.explanation(workspace, payment, 9_000));
	}

	@Test
	void paymentCanBeExplainedAgainAfterReversal() {
		UUID workspace = data.workspace();
		UUID payment = data.payment(workspace, 9_000);
		UUID first = data.explanation(workspace, payment, 9_000);
		jdbc.sql("UPDATE money_explanation SET reversed_at = now(), reversed_by = created_by WHERE id = ?")
			.param(first)
			.update();

		assertThatCode(() -> data.explanation(workspace, payment, 9_000)).doesNotThrowAnyException();
	}

}
