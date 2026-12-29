package com.paymatch.imports;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

/** Reads a whole CSV file, or rejects it with every bad row listed. */
final class CsvFile {

	static final int MAX_BYTES = 5 * 1024 * 1024;

	static final int MAX_ROWS = 10_000;

	private static final String BYTE_ORDER_MARK = "\uFEFF";

	private CsvFile() {
	}

	static <T> List<ParsedRow<T>> read(byte[] content, List<String> columns, List<RowError> errors,
			Function<RowReader, T> readRow) {
		if (content.length > MAX_BYTES) {
			throw new InvalidFileException("The file is larger than 5 MB");
		}
		List<ParsedRow<T>> rows = new ArrayList<>();
		// Empty lines are kept while parsing so that row numbers match the user's spreadsheet.
		CSVFormat format = CSVFormat.RFC4180.builder().setIgnoreEmptyLines(false).get();
		try (CSVParser parser = CSVParser.parse(new StringReader(decode(content)), format)) {
			boolean headerSeen = false;
			for (CSVRecord values : parser) {
				if (!headerSeen) {
					checkHeader(values, columns);
					headerSeen = true;
				}
				else if (!isEmptyLine(values)) {
					if (rows.size() == MAX_ROWS) {
						throw new InvalidFileException("The file has more than 10,000 rows");
					}
					int row = Math.toIntExact(values.getRecordNumber());
					rows.add(new ParsedRow<>(row, readRow(row, values, columns.size(), errors, readRow)));
				}
			}
		}
		catch (IOException | UncheckedIOException ex) {
			throw new InvalidFileException("The file is not valid CSV. Check for a missing quotation mark");
		}
		if (rows.isEmpty()) {
			throw new InvalidFileException("The file has no rows to import");
		}
		return rows;
	}

	static void rejectIfAny(List<RowError> errors) {
		if (!errors.isEmpty()) {
			throw new InvalidFileException("Nothing was imported. Fix the rows listed and try again", errors);
		}
	}

	private static <T> T readRow(int row, CSVRecord values, int columnCount, List<RowError> errors,
			Function<RowReader, T> readRow) {
		if (values.size() != columnCount) {
			errors.add(new RowError(row, "Expected " + columnCount + " columns but found " + values.size()));
			return null;
		}
		RowReader reader = new RowReader(row, values, errors);
		T value = readRow.apply(reader);
		return reader.isValid() ? value : null;
	}

	private static void checkHeader(CSVRecord values, List<String> columns) {
		List<String> found = values.stream().map(name -> name.strip().toLowerCase(Locale.ROOT)).toList();
		if (!found.equals(columns)) {
			throw new InvalidFileException("The first row must be: " + String.join(",", columns));
		}
	}

	private static boolean isEmptyLine(CSVRecord values) {
		return values.size() == 1 && values.get(0).isBlank();
	}

	private static String decode(byte[] content) {
		try {
			String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content)).toString();
			return text.startsWith(BYTE_ORDER_MARK) ? text.substring(1) : text;
		}
		catch (CharacterCodingException ex) {
			throw new InvalidFileException("The file is not UTF-8 text. Save it as \"CSV UTF-8\" and try again");
		}
	}

}
