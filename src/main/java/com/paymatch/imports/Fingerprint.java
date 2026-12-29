package com.paymatch.imports;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;

import com.paymatch.ledger.Direction;

/** Gives identical bank rows the same value, because a CSV row has no ID. */
final class Fingerprint {

	private Fingerprint() {
	}

	static String of(LocalDate date, String description, String reference, Direction direction, long amountMinor) {
		// The lengths keep "AB" + "C" different from "A" + "BC".
		String row = date + "|" + direction + "|" + amountMinor + "|" + description.length() + "|" + description + "|"
				+ reference.length() + "|" + reference;
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256").digest(row.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(hash);
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("Every Java runtime must support SHA-256", ex);
		}
	}

}
