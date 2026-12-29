package com.paymatch.api;

import java.util.List;
import java.util.function.IntFunction;

import com.paymatch.error.InvalidRequestException;

/** One page of a list. Knowing only whether more exists avoids counting every row. */
record Page<T>(List<T> items, boolean hasMore) {

	static final int SIZE = 50;

	private static final int MAX_NUMBER = 10_000;

	/** The query is given an offset, and must return up to one row more than a page holds. */
	static <T> Page<T> load(int number, IntFunction<List<T>> query) {
		if (number < 0 || number > MAX_NUMBER) {
			throw new InvalidRequestException("There is no such page");
		}
		List<T> rows = query.apply(number * SIZE);
		boolean hasMore = rows.size() > SIZE;
		return new Page<>(hasMore ? rows.subList(0, SIZE) : rows, hasMore);
	}

}
