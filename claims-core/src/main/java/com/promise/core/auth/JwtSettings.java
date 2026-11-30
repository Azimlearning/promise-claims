package com.promise.core.auth;

import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("promise.jwt")
public record JwtSettings(String issuer, Duration lifetime, Path signingKeyFile, Path publicKeyFile) {
}
