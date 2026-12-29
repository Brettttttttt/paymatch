package com.paymatch.imports;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.Pattern;

import org.apache.commons.csv.CSVRecord;

/** Reads the columns of one row, noting every problem instead of stopping at the first. */
class RowReader {

	private static final int MAX_TEXT = 200;

	private static final Pattern DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

	private static final Pattern MONEY = Pattern.compile("\\d{1,12}(\\.\\d{1,2})?");

	private final int row;

	private final CSVRecord values;

	private final List<RowError> errors;

	private final int errorsBefore;

	RowReader(int row, CSVRecord values, List<RowError> errors) {
		this.row = row;
		this.values = values;
		this.errors = errors;
		this.errorsBefore = errors.size();
	}

	boolean isValid() {
		return errors.size() == errorsBefore;
	}

	void reject(String message) {
		errors.add(new RowError(row, message));
	}

	String optionalText(int column, String name) {
		String text = values.get(column).strip();
		if (text.length() > MAX_TEXT) {
			reject(name + " is longer than " + MAX_TEXT + " characters");
		}
		if (text.chars().anyMatch(Character::isISOControl)) {
			reject(name + " contains characters that cannot be read");
		}
		return text;
	}

	String text(int column, String name) {
		String text = optionalText(column, name);
		if (text.isEmpty()) {
			reject(name + " is missing");
		}
		return text;
	}

	/** Returns null after noting a problem. */
	LocalDate date(int column, String name) {
		String text = values.get(column).strip();
		if (DATE.matcher(text).matches()) {
			try {
				return LocalDate.parse(text);
			}
			catch (DateTimeException ex) {
				// Right shape but not a real day, such as 2027-02-30. Reported below.
			}
		}
		reject(name + " must be a real date written as YYYY-MM-DD");
		return null;
	}

	boolean isEmpty(int column) {
		return values.get(column).isBlank();
	}

	/** Returns whole sen, or 0 after noting a problem. */
	long money(int column, String name) {
		String text = values.get(column).strip();
		if (!MONEY.matcher(text).matches()) {
			reject(name + " must be a plain number with at most 2 decimals, such as 1200.50");
			return 0;
		}
		long minor = new BigDecimal(text).movePointRight(2).longValueExact();
		if (minor == 0) {
			reject(name + " must be more than zero");
		}
		return minor;
	}

}
