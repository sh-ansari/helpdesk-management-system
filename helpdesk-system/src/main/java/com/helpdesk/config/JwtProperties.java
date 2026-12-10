package com.helpdesk.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        @NotBlank(message = "JWT secret must not be blank")
        String secret,

        @Min(value = 60, message = "JWT expiration must be at least 60 seconds")
        long expirationSeconds
) {
}
