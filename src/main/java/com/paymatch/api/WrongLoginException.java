package com.paymatch.api;

/** Does not say which part was wrong, so it cannot be used to find out who has an account. */
class WrongLoginException extends RuntimeException {

	WrongLoginException() {
		super("The email or password is wrong");
	}

}
