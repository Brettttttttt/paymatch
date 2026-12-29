package com.paymatch.api;

import java.util.List;

import com.paymatch.imports.RowError;

/** The one format for every error. The code is for programs, and the message is for people. */
record ApiError(String code, String message, List<RowError> rowErrors) {

	ApiError(String code, String message) {
		this(code, message, List.of());
	}

}
