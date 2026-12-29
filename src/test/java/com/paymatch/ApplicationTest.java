package com.paymatch;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ApplicationTest extends DatabaseTest {

	@Test
	void startsAndReachesTheDatabase() {
		assertThat(jdbc.sql("SELECT 1").query(Integer.class).single()).isEqualTo(1);
	}

}
