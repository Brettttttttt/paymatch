package com.paymatch;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/** Runs each test against real PostgreSQL and rolls its changes back afterwards. */
// Every test comes from one address, so the demo limit per address is raised here.
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
		properties = "paymatch.demo.max-per-address-per-hour=1000")
@Import({ TestcontainersConfiguration.class, TestData.class })
@Transactional
abstract class DatabaseTest {

	@Autowired
	JdbcClient jdbc;

	@Autowired
	TestData data;

	/** PostgreSQL aborts the transaction after an error, so call this last in a test. */
	static void assertViolates(String constraint, ThrowingCallable action) {
		assertThatThrownBy(action)
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("\"" + constraint + "\"");
	}

}
