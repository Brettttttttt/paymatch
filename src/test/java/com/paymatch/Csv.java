package com.paymatch;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import org.springframework.core.io.ClassPathResource;

/** Builds the files that tests import. */
final class Csv {

	private Csv() {
	}

	static byte[] sampleInvoices() {
		return sample("invoices.csv");
	}

	static byte[] sampleBankTransactions() {
		return sample("bank-transactions.csv");
	}

	static byte[] invoices(String... rows) {
		return file("invoice_number,customer_name,issue_date,due_date,amount", rows);
	}

	static byte[] bankTransactions(String... rows) {
		return file("date,description,reference,money_in,money_out", rows);
	}

	private static byte[] file(String header, String... rows) {
		return (header + "\n" + String.join("\n", rows)).getBytes(StandardCharsets.UTF_8);
	}

	private static byte[] sample(String name) {
		try {
			return new ClassPathResource("sample/" + name).getContentAsByteArray();
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

}
