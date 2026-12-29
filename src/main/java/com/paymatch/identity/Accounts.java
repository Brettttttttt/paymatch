package com.paymatch.identity;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paymatch.error.InvalidRequestException;

/** Accounts for real businesses. Sign-up is closed, so these are created by hand. */
@Service
public class Accounts {

	private static final int MIN_PASSWORD = 12;

	/** BCrypt cannot use more than this many bytes. */
	private static final int MAX_PASSWORD_BYTES = 72;

	private final JdbcClient jdbc;

	private final PasswordEncoder passwords;

	private final String unusedHash;

	Accounts(JdbcClient jdbc, PasswordEncoder passwords) {
		this.jdbc = jdbc;
		this.passwords = passwords;
		this.unusedHash = passwords.encode(UUID.randomUUID().toString());
	}

	public Optional<SignedIn> signIn(String email, String password) {
		Optional<Account> account = jdbc.sql("""
				SELECT u.id AS user_id, u.workspace_id, u.password_hash, w.name AS workspace_name
				FROM app_user u JOIN workspace w ON w.id = u.workspace_id
				WHERE lower(u.email) = lower(?)""").param(email).query(Account.class).optional();
		// Always checks a hash, so the response time does not reveal which emails exist.
		boolean matches = passwords.matches(password, account.map(Account::passwordHash).orElse(unusedHash));
		return account.filter(found -> matches)
			.map(found -> new SignedIn(new Actor(found.workspaceId(), found.userId()), found.workspaceName(), false,
					null));
	}

	@Transactional
	public Actor create(String workspaceName, String email, String password) {
		if (!email.contains("@")) {
			throw new InvalidRequestException("The email address is not valid");
		}
		if (password.length() < MIN_PASSWORD
				|| password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
			throw new InvalidRequestException("The password must have 12 to 72 characters");
		}
		UUID workspace = jdbc.sql("INSERT INTO workspace (name) VALUES (?) RETURNING id")
			.param(workspaceName)
			.query(UUID.class)
			.single();
		UUID user = jdbc.sql("INSERT INTO app_user (workspace_id, email, password_hash) VALUES (?, ?, ?) RETURNING id")
			.params(workspace, email, passwords.encode(password))
			.query(UUID.class)
			.single();
		return new Actor(workspace, user);
	}

	private record Account(UUID userId, UUID workspaceId, String passwordHash, String workspaceName) {
	}

}
