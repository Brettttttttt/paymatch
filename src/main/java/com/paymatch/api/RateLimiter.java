package com.paymatch.api;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.paymatch.error.TooManyRequestsException;

/** Counts attempts in memory, which is enough while PayMatch runs on one server. */
@Component
class RateLimiter {

	private static final int CLEAN_ABOVE = 10_000;

	private final ConcurrentMap<String, Window> windows = new ConcurrentHashMap<>();

	private final Clock clock;

	@Autowired
	RateLimiter() {
		this(Clock.systemUTC());
	}

	RateLimiter(Clock clock) {
		this.clock = clock;
	}

	/** Counts one attempt, and refuses it once there have been too many. */
	void check(String key, int max, Duration period) {
		Instant now = clock.instant();
		if (windows.size() > CLEAN_ABOVE) {
			windows.values().removeIf(window -> !now.isBefore(window.end()));
		}
		Window window = windows.compute(key, (k, current) -> current == null || !now.isBefore(current.end())
				? new Window(now.plus(period), 1) : new Window(current.end(), current.count() + 1));
		if (window.count() > max) {
			throw new TooManyRequestsException("Too many attempts. Please try again later");
		}
	}

	void reset(String key) {
		windows.remove(key);
	}

	private record Window(Instant end, int count) {
	}

}
