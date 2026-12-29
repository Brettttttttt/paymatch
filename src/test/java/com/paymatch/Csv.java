package com.paymatch;

import java.nio.charset.StandardCharsets;

import com.paymatch.demo.SampleFiles;

/** Builds the files that tests import. */
final class Csv {

	private Csv() {
	}

	static byte[] sampleInvoices() {
		return SampleFiles.invoices();
	}

	static byte[] sampleBankTransactions() {
		return SampleFiles.bankTransactions();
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

}
