package com.paymatch.api;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.paymatch.error.TooManyRequestsException;

class RateLimiterTest {

	private Instant now = Instant.parse("2027-01-04T00:00:00Z");

	private final RateLimiter limiter = new RateLimiter(new Clock() {
		@Override
		public Instant instant() {
			return now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}
	});

	@Test
	void refusesTooManyAttemptsUntilThePeriodEnds() {
		check("a");
		check("a");
		assertThatThrownBy(() -> check("a")).isInstanceOf(TooManyRequestsException.class);

		now = now.plus(Duration.ofMinutes(59));
		assertThatThrownBy(() -> check("a")).isInstanceOf(TooManyRequestsException.class);

		now = now.plus(Duration.ofMinutes(1));
		assertThatCode(() -> check("a")).doesNotThrowAnyException();
	}

	@Test
	void countsEachKeySeparatelyAndCanReset() {
		check("a");
		check("a");
		assertThatCode(() -> check("b")).doesNotThrowAnyException();

		limiter.reset("a");
		assertThatCode(() -> check("a")).doesNotThrowAnyException();
	}

	private void check(String key) {
		limiter.check(key, 2, Duration.ofHours(1));
	}

}
