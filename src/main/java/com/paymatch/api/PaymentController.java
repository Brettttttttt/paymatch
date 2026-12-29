package com.paymatch.api;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.paymatch.api.PaymentQueries.PaymentFilter;
import com.paymatch.api.PaymentQueries.PaymentView;
import com.paymatch.identity.Actor;
import com.paymatch.matching.ExplanationCategory;
import com.paymatch.matching.Explanations;

@RestController
class PaymentController {

	private final PaymentQueries queries;

	private final Explanations explanations;

	PaymentController(PaymentQueries queries, Explanations explanations) {
		this.queries = queries;
		this.explanations = explanations;
	}

	record ExplainRequest(ExplanationCategory category, String note) {
	}

	record Explained(UUID explanationId) {
	}

	@GetMapping("/api/bank-transactions")
	Page<PaymentView> list(@CurrentActor Actor actor, @RequestParam(defaultValue = "ALL") PaymentFilter status,
			@RequestParam(defaultValue = "0") int page) {
		return Page.load(page, offset -> queries.find(actor, status, Page.SIZE + 1, offset));
	}

	@PostMapping("/api/bank-transactions/{id}/explain")
	Explained explain(@CurrentActor Actor actor, @PathVariable UUID id, @RequestBody ExplainRequest request) {
		return new Explained(explanations.explain(actor, id, request.category(), request.note()));
	}

	@PostMapping("/api/explanations/{id}/reverse")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void reverse(@CurrentActor Actor actor, @PathVariable UUID id) {
		explanations.reverse(actor, id);
	}

}
