package com.paymatch.imports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.assertj.core.api.Assertions.tuple;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.paymatch.ledger.Direction;
import com.paymatch.ledger.NewBankTransaction;

class BankCsvTest {

	@Test
	void readsMoneyInAndMoneyOut() {
		assertThat(read("""
				2027-01-18,TRANSFER,INV-001,500.00,
				2027-01-29,BANK FEE,,,45.00
				""")).extracting(NewBankTransaction::direction, NewBankTransaction::amountMinor)
			.containsExactly(tuple(Direction.IN, 50_000L),
					tuple(Direction.OUT, 4_500L));
	}

	@Test
	void numbersIdenticalRowsSoThatBothAreKept() {
		List<NewBankTransaction> rows = read("""
				2027-01-18,TRANSFER,,50.00,
				2027-01-18,CASH,,50.00,
				2027-01-18,TRANSFER,,50.00,
				""");

		assertThat(rows).extracting(NewBankTransaction::occurrence).containsExactly(1, 1, 2);
		assertThat(rows.get(0).fingerprint()).isEqualTo(rows.get(2).fingerprint())
			.isNotEqualTo(rows.get(1).fingerprint());
	}

	@Test
	void anyDifferentColumnChangesTheFingerprint() {
		assertThat(read("""
				2027-01-18,AB,C,50.00,
				2027-01-19,AB,C,50.00,
				2027-01-18,A,BC,50.00,
				2027-01-18,AB,,50.00,
				2027-01-18,AB,C,50.01,
				2027-01-18,AB,C,,50.00
				""")).extracting(NewBankTransaction::fingerprint).doesNotHaveDuplicates();
	}

	@Test
	void needsExactlyOneAmount() {
		InvalidFileException error = catchThrowableOfType(InvalidFileException.class, () -> read("""
				2027-01-18,TRANSFER,,50.00,50.00
				2027-01-18,TRANSFER,,,
				"""));

		assertThat(error.rowErrors()).containsExactly(
				new RowError(2, "Fill in either money_in or money_out, not both"),
				new RowError(3, "Fill in either money_in or money_out, not both"));
	}

	private static List<NewBankTransaction> read(String rows) {
		byte[] file = ("date,description,reference,money_in,money_out\n" + rows).getBytes(StandardCharsets.UTF_8);
		return BankCsv.read(file).stream().map(ParsedRow::value).toList();
	}

}
