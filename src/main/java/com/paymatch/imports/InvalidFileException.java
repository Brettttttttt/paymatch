package com.paymatch.imports;

import java.util.List;

/** Nothing from the file was imported. */
public class InvalidFileException extends RuntimeException {

	private final transient List<RowError> rowErrors;

	InvalidFileException(String message) {
		this(message, List.of());
	}

	InvalidFileException(String message, List<RowError> rowErrors) {
		super(message);
		this.rowErrors = List.copyOf(rowErrors);
	}

	public List<RowError> rowErrors() {
		return rowErrors;
	}

}
