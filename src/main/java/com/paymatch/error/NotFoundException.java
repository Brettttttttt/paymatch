package com.paymatch.error;

/** The record does not exist, or belongs to another workspace. */
public class NotFoundException extends RuntimeException {

	public NotFoundException(String message) {
		super(message);
	}

}
