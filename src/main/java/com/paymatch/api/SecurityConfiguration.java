package com.paymatch.api;

import java.io.IOException;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

@Configuration
class SecurityConfiguration {

	static final String ACCOUNT = "ACCOUNT";

	static final String DEMO = "DEMO";

	private static final String CONTENT_POLICY = "default-src 'self'; img-src 'self' data:; "
			+ "base-uri 'none'; form-action 'self'; frame-ancestors 'none'; object-src 'none'";

	@Bean
	SecurityFilterChain security(HttpSecurity http, JsonMapper json) throws Exception {
		return http
			// The browser must copy a cookie into a header, which another site's page cannot do.
			.csrf(csrf -> csrf.spa())
			.authorizeHttpRequests(requests -> requests
				.requestMatchers(HttpMethod.POST, "/api/login", "/api/logout", "/api/demo")
				.permitAll()
				.requestMatchers(HttpMethod.GET, "/api/session")
				.permitAll()
				// Demos are public, so nobody should put a real bank statement in one.
				.requestMatchers(HttpMethod.POST, "/api/imports/invoices", "/api/imports/bank-transactions")
				.hasRole(ACCOUNT)
				.requestMatchers("/api/demo/reimport")
				.hasRole(DEMO)
				.requestMatchers("/api/**")
				.authenticated()
				.anyRequest()
				.permitAll())
			.addFilterBefore(new DemoExpiryFilter(), AuthorizationFilter.class)
			.exceptionHandling(errors -> errors
				.authenticationEntryPoint((request, response, ex) -> write(response, json, HttpStatus.UNAUTHORIZED,
						new ApiError("NOT_SIGNED_IN", "Please log in")))
				.accessDeniedHandler((request, response, ex) -> write(response, json, HttpStatus.FORBIDDEN,
						new ApiError("NOT_ALLOWED", "This action is not allowed"))))
			.logout(logout -> logout.logoutUrl("/api/logout")
				.logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
			.requestCache(cache -> cache.disable())
			.headers(headers -> headers.contentSecurityPolicy(policy -> policy.policyDirectives(CONTENT_POLICY)))
			.build();
	}

	@Bean
	SecurityContextRepository securityContextRepository() {
		return new HttpSessionSecurityContextRepository();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	private static void write(HttpServletResponse response, JsonMapper json, HttpStatus status, ApiError error)
			throws IOException {
		response.setStatus(status.value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.getOutputStream().write(json.writeValueAsBytes(error));
	}

}
