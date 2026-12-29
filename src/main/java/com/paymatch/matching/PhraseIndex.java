package com.paymatch.matching;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Finds known phrases inside a bank description by whole words, so INV-1 is not found in INV-10. Case and
 * punctuation are ignored, because banks often change both.
 */
class PhraseIndex<T> {

	private static final Pattern NOT_LETTER_OR_DIGIT = Pattern.compile("[^\\p{L}\\p{N}]+");

	private final Map<List<String>, List<T>> phrases = new HashMap<>();

	private int longest;

	void add(List<String> phrase, T value) {
		if (!phrase.isEmpty()) {
			phrases.computeIfAbsent(phrase, key -> new ArrayList<>()).add(value);
			longest = Math.max(longest, phrase.size());
		}
	}

	/** Where phrases overlap, the longest wins: KEDAI AMAN JAYA is not also KEDAI AMAN. */
	List<T> findIn(String text) {
		List<String> words = words(text);
		Map<List<String>, List<T>> found = new HashMap<>();
		int start = 0;
		while (start < words.size()) {
			int length = Math.min(longest, words.size() - start);
			while (length > 0 && !phrases.containsKey(words.subList(start, start + length))) {
				length--;
			}
			if (length > 0) {
				List<String> phrase = words.subList(start, start + length);
				found.put(phrase, phrases.get(phrase));
			}
			start += Math.max(length, 1);
		}
		return found.values().stream().flatMap(List::stream).toList();
	}

	static List<String> words(String text) {
		return Arrays.stream(NOT_LETTER_OR_DIGIT.split(text.toUpperCase(Locale.ROOT)))
			.filter(word -> !word.isEmpty())
			.toList();
	}

}
