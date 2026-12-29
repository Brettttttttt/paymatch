package com.paymatch.ledger;

import java.util.Locale;

public final class Money {

	private Money() {
	}

	/** Shows whole sen as ringgit, such as RM1,200.50. */
	public static String format(long amountMinor) {
		return String.format(Locale.ROOT, "RM%,d.%02d", amountMinor / 100, amountMinor % 100);
	}

}
