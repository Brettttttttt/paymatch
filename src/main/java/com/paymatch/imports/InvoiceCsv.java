package com.paymatch.imports;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.paymatch.ledger.NewInvoice;

final class InvoiceCsv {

	private static final List<String> COLUMNS = List.of("invoice_number", "customer_name", "issue_date", "due_date",
			"amount");

	private InvoiceCsv() {
	}

	static List<ParsedRow<NewInvoice>> read(byte[] content) {
		List<RowError> errors = new ArrayList<>();
		List<ParsedRow<NewInvoice>> rows = CsvFile.read(content, COLUMNS, errors, InvoiceCsv::readRow);
		rejectRepeatedNumbers(rows, errors);
		CsvFile.rejectIfAny(errors);
		return rows;
	}

	private static NewInvoice readRow(RowReader row) {
		// Capitals only, so INV-001 and inv-001 cannot become two invoices.
		String number = row.text(0, "invoice_number").toUpperCase(Locale.ROOT);
		String customer = row.text(1, "customer_name");
		LocalDate issued = row.date(2, "issue_date");
		LocalDate due = row.date(3, "due_date");
		long amount = row.money(4, "amount");
		if (issued != null && due != null && due.isBefore(issued)) {
			row.reject("due_date is before issue_date");
		}
		return new NewInvoice(number, customer, issued, due, amount);
	}

	private static void rejectRepeatedNumbers(List<ParsedRow<NewInvoice>> rows, List<RowError> errors) {
		Map<String, Integer> firstRows = new HashMap<>();
		for (ParsedRow<NewInvoice> row : rows) {
			if (row.value() != null) {
				Integer first = firstRows.putIfAbsent(row.value().number(), row.row());
				if (first != null) {
					errors.add(new RowError(row.row(), row.value().number() + " is already on row " + first));
				}
			}
		}
	}

}
