package com.paymatch.demo;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("paymatch.demo")
public record DemoSettings(Duration lifetime, int maxActive, int maxPerAddressPerHour) {
}
