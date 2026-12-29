package com.paymatch.imports;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.paymatch.ledger.Direction;
import com.paymatch.ledger.NewBankTransaction;

final class BankCsv {

	private static final List<String> COLUMNS = List.of("date", "description", "reference", "money_in", "money_out");

	private static final int MONEY_IN = 3;

	private static final int MONEY_OUT = 4;

	private BankCsv() {
	}

	static List<ParsedRow<NewBankTransaction>> read(byte[] content) {
		List<RowError> errors = new ArrayList<>();
		Map<String, Integer> timesSeen = new HashMap<>();
		List<ParsedRow<NewBankTransaction>> rows = CsvFile.read(content, COLUMNS, errors,
				row -> readRow(row, timesSeen));
		CsvFile.rejectIfAny(errors);
		return rows;
	}

	private static NewBankTransaction readRow(RowReader row, Map<String, Integer> timesSeen) {
		LocalDate date = row.date(0, "date");
		String description = row.text(1, "description");
		String reference = row.optionalText(2, "reference");
		if (row.isEmpty(MONEY_IN) == row.isEmpty(MONEY_OUT)) {
			row.reject("Fill in either money_in or money_out, not both");
			return null;
		}
		Direction direction = row.isEmpty(MONEY_OUT) ? Direction.IN : Direction.OUT;
		long amount = direction == Direction.IN ? row.money(MONEY_IN, "money_in") : row.money(MONEY_OUT, "money_out");
		if (!row.isValid()) {
			return null;
		}
		String fingerprint = Fingerprint.of(date, description, reference, direction, amount);
		int occurrence = timesSeen.merge(fingerprint, 1, Integer::sum);
		return new NewBankTransaction(date, description, reference, direction, amount, fingerprint, occurrence);
	}

}
