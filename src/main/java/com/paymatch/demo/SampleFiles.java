package com.paymatch.demo;

import java.io.IOException;
import java.io.UncheckedIOException;

import org.springframework.core.io.ClassPathResource;

/** Invented invoices and payments. */
public final class SampleFiles {

	private SampleFiles() {
	}

	public static byte[] invoices() {
		return read("invoices.csv");
	}

	public static byte[] bankTransactions() {
		return read("bank-transactions.csv");
	}

	private static byte[] read(String name) {
		try {
			return new ClassPathResource("sample/" + name).getContentAsByteArray();
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

}
