package com.paymatch.api;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.paymatch.identity.Actor;
import com.paymatch.matching.InvoiceVoiding;

@RestController
class InvoiceController {

	private final InvoiceVoiding voiding;

	private final JdbcClient jdbc;

	InvoiceController(InvoiceVoiding voiding, JdbcClient jdbc) {
		this.voiding = voiding;
		this.jdbc = jdbc;
	}

	enum InvoiceStatus {

		OPEN, PARTLY_PAID, PAID, VOIDED

	}

	/** OWED means open or partly paid. */
	enum InvoiceFilter {

		ALL, OWED, OPEN, PARTLY_PAID, PAID, VOIDED

	}

	record InvoiceView(UUID id, String number, String customerName, LocalDate issueDate, LocalDate dueDate,
			long amountMinor, long paidMinor, long owedMinor, InvoiceStatus status, String voidReason) {
	}

	record VoidRequest(String reason) {
	}

	@GetMapping("/api/invoices")
	Page<InvoiceView> list(@CurrentActor Actor actor, @RequestParam(defaultValue = "ALL") InvoiceFilter status,
			@RequestParam(defaultValue = "") String search, @RequestParam(defaultValue = "0") int page) {
		return Page.load(page, offset -> jdbc.sql("""
				SELECT * FROM (
				    SELECT id, invoice_number AS number, customer_name, issue_date, due_date, amount_minor,
				           allocated_minor AS paid_minor,
				           CASE WHEN voided_at IS NULL THEN amount_minor - allocated_minor ELSE 0 END AS owed_minor,
				           CASE WHEN voided_at IS NOT NULL THEN 'VOIDED'
				                WHEN allocated_minor = 0 THEN 'OPEN'
				                WHEN allocated_minor < amount_minor THEN 'PARTLY_PAID'
				                ELSE 'PAID' END AS status,
				           void_reason
				    FROM invoice WHERE workspace_id = :workspace
				) i
				WHERE (:status = 'ALL' OR status = :status OR (:status = 'OWED' AND owed_minor > 0))
				  AND (strpos(lower(number), lower(:search)) > 0 OR strpos(lower(customer_name), lower(:search)) > 0)
				ORDER BY due_date, number, id LIMIT :limit OFFSET :offset""")
			.param("workspace", actor.workspaceId())
			.param("status", status.name())
			.param("search", search.strip().replace("\0", ""))
			.param("limit", Page.SIZE + 1)
			.param("offset", offset)
			.query(InvoiceView.class)
			.list());
	}

	@PostMapping("/api/invoices/{id}/void")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void voidInvoice(@CurrentActor Actor actor, @PathVariable UUID id, @RequestBody VoidRequest request) {
		voiding.voidInvoice(actor, id, request.reason());
	}

}
