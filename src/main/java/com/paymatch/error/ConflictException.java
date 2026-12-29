package com.paymatch.error;

/** The request is valid, but no longer fits the current state of the books. */
public class ConflictException extends RuntimeException {

	public ConflictException(String message) {
		super(message);
	}

}
