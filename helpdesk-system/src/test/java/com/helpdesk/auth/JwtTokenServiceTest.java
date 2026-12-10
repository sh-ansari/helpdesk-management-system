package com.helpdesk.auth;

import com.helpdesk.config.JwtConfig;
import com.helpdesk.config.JwtProperties;
import com.helpdesk.user.Role;
import com.helpdesk.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;

import javax.crypto.SecretKey;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenServiceTest {

    @Test
    void generateToken_shouldProduceValidDecodableJwtWithExpectedClaims() {
        JwtProperties properties = new JwtProperties("test-secret-key-must-be-at-least-32-bytes!", 3600L);
        JwtConfig jwtConfig = new JwtConfig();
        SecretKey key = jwtConfig.jwtSigningKey(properties);
        JwtEncoder encoder = jwtConfig.jwtEncoder(key);
        JwtDecoder decoder = jwtConfig.jwtDecoder(key);

        JwtTokenService tokenService = new JwtTokenService(encoder, properties);

        User user = new User();
        user.setId(42L);
        user.setFullName("Jane Employee");
        user.setEmail("jane@helpdesk.com");
        user.setRole(Role.EMPLOYEE);

        String token = tokenService.generateToken(user);
        Jwt decoded = decoder.decode(token);

        assertThat(decoded.getSubject()).isEqualTo("jane@helpdesk.com");
        assertThat(decoded.getClaimAsString("role")).isEqualTo("EMPLOYEE");
        assertThat(decoded.<Long>getClaim("userId")).isEqualTo(42L);
        assertThat(decoded.getClaimAsString("fullName")).isEqualTo("Jane Employee");
    }
}
