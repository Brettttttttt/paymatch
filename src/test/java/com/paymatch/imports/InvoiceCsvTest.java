package com.paymatch.imports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.paymatch.ledger.NewInvoice;

class InvoiceCsvTest {

	private static final String HEADER = "invoice_number,customer_name,issue_date,due_date,amount\n";

	@Test
	void readsAmountsAsWholeSen() {
		assertThat(InvoiceCsv.read(csv("INV-001,\"Aman, Bina\",2027-01-04,2027-02-03,1200.5\n"))).singleElement()
			.isEqualTo(new ParsedRow<>(2, new NewInvoice("INV-001", "Aman, Bina", LocalDate.of(2027, 1, 4),
					LocalDate.of(2027, 2, 3), 120_050)));
	}

	@Test
	void acceptsAFileSavedByExcel() {
		byte[] file = ("\uFEFF" + HEADER + "inv-001,Bina,2027-01-04,2027-02-03,5\n").replace("\n", "\r\n")
			.getBytes(StandardCharsets.UTF_8);

		assertThat(InvoiceCsv.read(file)).extracting(row -> row.value().number()).containsExactly("INV-001");
	}

	@Test
	void listsEveryProblemWithItsSpreadsheetRow() {
		InvalidFileException error = rejected("""
				INV-001,Bina,2027-01-04,2027-02-03,12.345

				INV-002,,2027-02-30,2027-02-03,-5
				INV-003,Bina,2027-02-03,2027-01-04,0
				INV-004,Bina
				""");

		assertThat(error.rowErrors()).containsExactly(
				new RowError(2, "amount must be a plain number with at most 2 decimals, such as 1200.50"),
				new RowError(4, "customer_name is missing"),
				new RowError(4, "issue_date must be a real date written as YYYY-MM-DD"),
				new RowError(4, "amount must be a plain number with at most 2 decimals, such as 1200.50"),
				new RowError(5, "amount must be more than zero"), new RowError(5, "due_date is before issue_date"),
				new RowError(6, "Expected 5 columns but found 2"));
	}

	@Test
	void rejectsANumberUsedTwiceInOneFile() {
		assertThat(rejected("""
				INV-001,Bina,2027-01-04,2027-02-03,5
				inv-001,Bina,2027-01-04,2027-02-03,5
				""").rowErrors()).containsExactly(new RowError(3, "INV-001 is already on row 2"));
	}

	@Test
	void rejectsTextThatPostgresCannotStore() {
		assertThat(rejected("INV-001,Bi\0na,2027-01-04,2027-02-03,5\n").rowErrors())
			.containsExactly(new RowError(2, "customer_name contains characters that cannot be read"));
	}

	@Test
	void rejectsFilesItCannotRead() {
		assertThat(rejected("").getMessage()).isEqualTo("The file has no rows to import");
		assertThat(rejected("\"INV-001,Bina\n").getMessage()).startsWith("The file is not valid CSV");
		assertThat(rejected("INV-001,Bina,2027-01-04,2027-02-03,5\n".repeat(CsvFile.MAX_ROWS + 1)).getMessage())
			.isEqualTo("The file has more than 10,000 rows");
		assertThat(rejected(new byte[CsvFile.MAX_BYTES + 1]).getMessage()).isEqualTo("The file is larger than 5 MB");
		assertThat(rejected(new byte[] { (byte) 0xC3, 0x28 }).getMessage()).startsWith("The file is not UTF-8 text");
		assertThat(rejected("number,name\n".getBytes(StandardCharsets.UTF_8)).getMessage())
			.isEqualTo("The first row must be: invoice_number,customer_name,issue_date,due_date,amount");
	}

	private static byte[] csv(String rows) {
		return (HEADER + rows).getBytes(StandardCharsets.UTF_8);
	}

	private static InvalidFileException rejected(String rows) {
		return rejected(csv(rows));
	}

	private static InvalidFileException rejected(byte[] file) {
		return catchThrowableOfType(InvalidFileException.class, () -> InvoiceCsv.read(file));
	}

}
