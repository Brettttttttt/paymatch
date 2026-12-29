package com.paymatch.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.paymatch.identity.Actor;
import com.paymatch.identity.SignedIn;

class DemoExpiryFilterTest {

	private final MockHttpSession session = new MockHttpSession();

	@AfterEach
	void clear() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void anExpiredDemoIsSignedOut() throws Exception {
		filterAs(Instant.now().minusSeconds(1));

		assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
		assertThat(session.isInvalid()).isTrue();
	}

	@Test
	void anActiveDemoAndAnAccountStaySignedIn() throws Exception {
		for (Instant expiresAt : new Instant[] { Instant.now().plusSeconds(60), null }) {
			filterAs(expiresAt);

			assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
			assertThat(session.isInvalid()).isFalse();
		}
	}

	private void filterAs(Instant expiresAt) throws Exception {
		SignedIn user = new SignedIn(new Actor(UUID.randomUUID(), UUID.randomUUID()), "Demo", expiresAt != null,
				expiresAt);
		SecurityContextHolder.getContext()
			.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setSession(session);
		new DemoExpiryFilter().doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
	}

}
