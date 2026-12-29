package com.paymatch.api;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.paymatch.demo.DemoSettings;
import com.paymatch.demo.Demos;
import com.paymatch.error.InvalidRequestException;
import com.paymatch.identity.Accounts;
import com.paymatch.identity.SignedIn;
import com.paymatch.imports.ImportResult;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@RestController
class SessionController {

	private static final int LOGINS_PER_EMAIL = 10;

	private static final int LOGINS_PER_ADDRESS = 100;

	private static final Duration LOGIN_PERIOD = Duration.ofMinutes(15);

	private final Accounts accounts;

	private final Demos demos;

	private final DemoSettings demoSettings;

	private final RateLimiter limiter;

	private final SecurityContextRepository sessions;

	private final ChangeSessionIdAuthenticationStrategy newSessionId = new ChangeSessionIdAuthenticationStrategy();

	SessionController(Accounts accounts, Demos demos, DemoSettings demoSettings, RateLimiter limiter,
			SecurityContextRepository sessions) {
		this.accounts = accounts;
		this.demos = demos;
		this.demoSettings = demoSettings;
		this.limiter = limiter;
		this.sessions = sessions;
	}

	record Login(String email, String password) {
	}

	record SessionView(String workspaceName, boolean demo, Instant expiresAt) {

		static SessionView of(SignedIn user) {
			return new SessionView(user.workspaceName(), user.demo(), user.expiresAt());
		}

	}

	/** Returns 204 when nobody is signed in, because that is not an error. */
	@GetMapping("/api/session")
	ResponseEntity<SessionView> session(@AuthenticationPrincipal SignedIn user) {
		return user == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(SessionView.of(user));
	}

	@PostMapping("/api/login")
	SessionView login(@RequestBody Login login, HttpServletRequest request, HttpServletResponse response) {
		if (login.email() == null || login.password() == null) {
			throw new InvalidRequestException("Enter your email and password");
		}
		String address = request.getRemoteAddr();
		String emailKey = "login:" + address + ":" + login.email().strip().toLowerCase(Locale.ROOT);
		limiter.check("login:" + address, LOGINS_PER_ADDRESS, LOGIN_PERIOD);
		limiter.check(emailKey, LOGINS_PER_EMAIL, LOGIN_PERIOD);
		SignedIn user = accounts.signIn(login.email().strip(), login.password()).orElseThrow(WrongLoginException::new);
		limiter.reset(emailKey);
		return signIn(user, request, response);
	}

	@PostMapping("/api/demo")
	SessionView startDemo(HttpServletRequest request, HttpServletResponse response) {
		limiter.check("demo:" + request.getRemoteAddr(), demoSettings.maxPerAddressPerHour(), Duration.ofHours(1));
		return signIn(demos.start(), request, response);
	}

	@PostMapping("/api/demo/reimport")
	ImportResult importSampleAgain(@AuthenticationPrincipal SignedIn user) {
		return demos.importBankFileAgain(user.actor());
	}

	private SessionView signIn(SignedIn user, HttpServletRequest request, HttpServletResponse response) {
		String role = user.demo() ? SecurityConfiguration.DEMO : SecurityConfiguration.ACCOUNT;
		var authentication = UsernamePasswordAuthenticationToken.authenticated(user, null,
				List.of(new SimpleGrantedAuthority("ROLE_" + role)));
		// A session ID known before login must not work after it.
		newSessionId.onAuthentication(authentication, request, response);
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		SecurityContextHolder.setContext(context);
		sessions.saveContext(context, request, response);
		return SessionView.of(user);
	}

}
