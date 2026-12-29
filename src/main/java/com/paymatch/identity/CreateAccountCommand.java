package com.paymatch.identity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

/** Creates one account and stops. See the README for how to run it. */
@Component
@ConditionalOnProperty("paymatch.new-account.email")
class CreateAccountCommand implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(CreateAccountCommand.class);

	private final Accounts accounts;

	private final ApplicationContext context;

	private final String workspaceName;

	private final String email;

	private final String password;

	CreateAccountCommand(Accounts accounts, ApplicationContext context,
			@Value("${paymatch.new-account.workspace}") String workspaceName,
			@Value("${paymatch.new-account.email}") String email,
			@Value("${paymatch.new-account.password}") String password) {
		this.accounts = accounts;
		this.context = context;
		this.workspaceName = workspaceName;
		this.email = email;
		this.password = password;
	}

	@Override
	public void run(ApplicationArguments args) {
		accounts.create(workspaceName, email, password);
		log.info("Account created for workspace {}", workspaceName);
		System.exit(SpringApplication.exit(context));
	}

}
