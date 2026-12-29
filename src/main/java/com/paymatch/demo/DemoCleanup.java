package com.paymatch.demo;

import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Deletes expired demos, using a database user that can do nothing else. */
@Component
public class DemoCleanup {

	private static final Logger log = LoggerFactory.getLogger(DemoCleanup.class);

	private final JdbcClient jdbc;

	DemoCleanup(JdbcConnectionDetails database, @Value("${paymatch.cleanup.username}") String username,
			@Value("${paymatch.cleanup.password}") String password) {
		// Connects only when it runs, so no connection is held in between.
		this.jdbc = JdbcClient.create(new DriverManagerDataSource(database.getJdbcUrl(), username, password));
	}

	@Scheduled(initialDelay = 5, fixedDelay = 60, timeUnit = TimeUnit.MINUTES)
	public int deleteExpired() {
		int deleted = jdbc.sql("SELECT delete_expired_demos()").query(Integer.class).single();
		log.info("Deleted {} expired demos", deleted);
		return deleted;
	}

}
