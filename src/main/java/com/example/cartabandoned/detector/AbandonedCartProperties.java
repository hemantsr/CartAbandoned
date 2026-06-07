package com.example.cartabandoned.detector;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "abandoned-cart")
public record AbandonedCartProperties(Duration inactivityDuration) {
}
