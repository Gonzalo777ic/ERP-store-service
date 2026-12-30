package com.valeerp.kernel.access;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "valeerp.identity")
public record IdentityAccessProperties(
        String baseUrl,
        String accessPath,
        Duration timeout,
        Duration cacheTtl,
        int cacheSize
) {
}
