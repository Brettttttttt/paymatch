package com.paymatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.paymatch.Browser.Reply;
import com.paymatch.error.InvalidRequestException;

class LoginTest extends HttpTest {

	private static final List<String> PUBLIC = List.of("GET /api/session", "POST /api/login", "POST /api/demo");

	@Autowired
	RequestMappingHandlerMapping requestMappingHandlerMapping;

	@Test
	void everyOtherEndpointNeedsALogin() {
		Browser browser = newBrowser();
		List<String> checked = new ArrayList<>();
		requestMappingHandlerMapping.getHandlerMethods().keySet().forEach(mapping -> {
			for (String pattern : mapping.getPatternValues()) {
				for (RequestMethod method : mapping.getMethodsCondition().getMethods()) {
					String endpoint = method + " " + pattern;
					if (pattern.startsWith("/api") && !PUBLIC.contains(endpoint)) {
						String path = pattern.replace("{id}", UUID.randomUUID().toString());
						Reply reply = method.asHttpMethod() == HttpMethod.GET ? browser.get(path) : browser.post(path);
						assertThat(reply.status()).as(endpoint).isEqualTo(401);
						assertThat(reply.code()).as(endpoint).isEqualTo("NOT_SIGNED_IN");
						checked.add(endpoint);
					}
				}
			}
		});
		assertThat(checked).hasSizeGreaterThan(15);
	}

	@Test
	void loggingInAndOut() {
		Business business = newBusiness();
		Browser browser = business.browser();

		Reply session = browser.get("/api/session");
		assertThat(session.body().path("workspaceName").asString()).isEqualTo("Kedai Aman");
		assertThat(session.body().path("demo").asBoolean()).isFalse();

		assertThat(browser.post("/api/logout").status()).isEqualTo(204);
		assertThat(browser.get("/api/session").status()).isEqualTo(204);
		assertThat(browser.get("/api/overview").status()).isEqualTo(401);
		assertThat(browser.login(business.email().toUpperCase(), PASSWORD).status()).isEqualTo(200);
	}

	@Test
	void aWrongEmailAndAWrongPasswordLookTheSame() {
		String email = newBusiness().email();

		Reply wrongPassword = newBrowser().login(email, "not the password");
		Reply wrongEmail = newBrowser().login("nobody@example.com", PASSWORD);

		assertThat(wrongPassword.status()).isEqualTo(401);
		assertThat(wrongPassword.body()).isEqualTo(wrongEmail.body());
	}

	@Test
	void loginGivesANewSessionId() {
		Browser browser = newBrowser();
		browser.post("/api/demo");
		String before = browser.cookie("paymatch_session");

		assertThat(browser.login(newBusiness().email(), PASSWORD).status()).isEqualTo(200);

		assertThat(browser.cookie("paymatch_session")).isNotNull().isNotEqualTo(before);
	}

	@Test
	void guessingAPasswordIsSlowedDown() {
		String email = newBusiness().email();
		Browser browser = newBrowser();
		for (int i = 0; i < 10; i++) {
			assertThat(browser.login(email, "wrong password " + i).status()).isEqualTo(401);
		}

		assertThat(browser.login(email, PASSWORD).status()).isEqualTo(429);
	}

	@Test
	void aRequestFromAnotherSiteIsRefused() {
		Browser browser = newBusiness().browser();

		Reply reply = browser.postWithoutCsrfToken("/api/matches/confirm-strong");

		assertThat(reply.status()).isEqualTo(403);
		assertThat(reply.code()).isEqualTo("NOT_ALLOWED");
	}

	@Test
	void theSessionCookieIsHiddenFromScripts() {
		Reply reply = newBrowser().post("/api/demo");

		assertThat(reply.raw().headers().allValues("Set-Cookie")).filteredOn(c -> c.startsWith("paymatch_session="))
			.singleElement()
			.asString()
			.contains("HttpOnly", "SameSite=Lax");
		assertThat(reply.raw().headers().firstValue("Content-Security-Policy")).hasValueSatisfying(
				policy -> assertThat(policy).contains("default-src 'self'", "frame-ancestors 'none'"));
	}

	@Test
	void passwordsAreHashedAndMustBeLong() {
		Business business = newBusiness();

		assertThat(jdbc.sql("SELECT password_hash FROM app_user WHERE id = ?")
			.param(business.actor().userId())
			.query(String.class)
			.single()).startsWith("{bcrypt}").doesNotContain(PASSWORD);
		assertThatThrownBy(() -> accounts.create("Short", "short@example.com", "elevenchars"))
			.isInstanceOf(InvalidRequestException.class);
	}

	@Test
	void aRequestItCannotReadIsA400() {
		Browser browser = newBusiness().browser();

		assertThat(browser.post("/api/matches/not-a-uuid/confirm").code()).isEqualTo("INVALID_REQUEST");
		assertThat(browser.post("/api/matches", List.of(1)).status()).isEqualTo(400);
		assertThat(browser.get("/api/invoices?status=NOPE").status()).isEqualTo(400);
		assertThat(browser.get("/api/invoices?page=-1").status()).isEqualTo(400);
		assertThat(browser.get("/api/nothing-here").status()).isEqualTo(404);
		assertThat(newBrowser().post("/api/login", Map.of("email", "a@example.com")).status()).isEqualTo(400);
	}

}
