package com.paymatch;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.paymatch.identity.Accounts;
import com.paymatch.identity.Actor;

/** Tests the running server from the outside. */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
abstract class HttpTest extends DatabaseTest {

	static final String PASSWORD = "correct horse battery";

	@LocalServerPort
	int port;

	@Autowired
	Accounts accounts;

	Browser newBrowser() {
		return new Browser(port);
	}

	record Business(Actor actor, String email, Browser browser) {
	}

	/** Creates an account with its own workspace and logs in. */
	Business newBusiness() {
		String email = UUID.randomUUID() + "@example.com";
		Actor actor = accounts.create("Kedai Aman", email, PASSWORD);
		Browser browser = newBrowser();
		if (browser.login(email, PASSWORD).status() != 200) {
			throw new IllegalStateException("Could not log in");
		}
		return new Business(actor, email, browser);
	}

}
