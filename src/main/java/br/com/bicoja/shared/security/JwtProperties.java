package br.com.bicoja.shared.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("bicoja.jwt")
public record JwtProperties(String secret, Duration ttl) {
}
