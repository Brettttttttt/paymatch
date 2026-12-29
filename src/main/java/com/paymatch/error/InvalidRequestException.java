package com.paymatch.error;

/** The request makes no sense, whatever the state of the books. */
public class InvalidRequestException extends RuntimeException {

	public InvalidRequestException(String message) {
		super(message);
	}

}
