package com.paymatch.matching;

import com.paymatch.error.InvalidRequestException;

/** Checks text typed by a person. */
final class Note {

	private static final int MAX = 500;

	private Note() {
	}

	static String require(String text, String name) {
		if (text == null || text.isBlank()) {
			throw new InvalidRequestException(name + " is required");
		}
		if (text.length() > MAX) {
			throw new InvalidRequestException(name + " is longer than " + MAX + " characters");
		}
		// PostgreSQL cannot store this character.
		if (text.indexOf('\0') >= 0) {
			throw new InvalidRequestException(name + " contains characters that cannot be read");
		}
		return text.strip();
	}

}
