package com.paymatch.api;

import java.io.IOException;
import java.time.Instant;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.paymatch.identity.Actor;
import com.paymatch.imports.ImportResult;
import com.paymatch.imports.ImportService;

@RestController
class ImportController {

	private final ImportService imports;

	private final JdbcClient jdbc;

	ImportController(ImportService imports, JdbcClient jdbc) {
		this.imports = imports;
		this.jdbc = jdbc;
	}

	record ImportView(UUID id, String type, String filename, int rowsAdded, int rowsSkipped, Instant createdAt,
			Instant undoneAt) {
	}

	@GetMapping("/api/imports")
	Page<ImportView> list(@CurrentActor Actor actor, @RequestParam(defaultValue = "0") int page) {
		return Page.load(page, offset -> jdbc.sql("""
				SELECT id, type, filename, rows_added, rows_skipped, created_at, undone_at
				FROM import_batch WHERE workspace_id = ? ORDER BY id DESC LIMIT ? OFFSET ?""")
			.params(actor.workspaceId(), Page.SIZE + 1, offset)
			.query(ImportView.class)
			.list());
	}

	@PostMapping("/api/imports/invoices")
	ImportResult importInvoices(@CurrentActor Actor actor, @RequestParam MultipartFile file) throws IOException {
		return imports.importInvoices(actor, file.getOriginalFilename(), file.getBytes());
	}

	@PostMapping("/api/imports/bank-transactions")
	ImportResult importBankTransactions(@CurrentActor Actor actor, @RequestParam MultipartFile file)
			throws IOException {
		return imports.importBankTransactions(actor, file.getOriginalFilename(), file.getBytes());
	}

	@PostMapping("/api/imports/{id}/undo")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void undo(@CurrentActor Actor actor, @PathVariable UUID id) {
		imports.undo(actor, id);
	}

}
