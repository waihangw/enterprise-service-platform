package com.waihang.esp.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SecurityConfigTest {
    private final SecurityConfig config = new SecurityConfig();

    @Test
    void rejectsJwtSecretsShorterThan256Bits() {
        assertThrows(IllegalStateException.class, () -> config.jwtSecretKey("c2hvcnQ="));
    }

    @Test
    void jwtWithoutRolesClaimHasNoGrantedAuthorities() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject("user@example.com")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();

        JwtAuthenticationToken authentication =
                (JwtAuthenticationToken) config.jwtAuthenticationConverter().convert(jwt);

        assertNotNull(authentication);
        assertTrue(authentication.getAuthorities().isEmpty());
    }

    @Test
    void mapsEveryRoleClaimToSpringRoleAuthority() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject("user@example.com")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .claim("roles", List.of("USER", "SUPPORT"))
                .build();

        JwtAuthenticationToken authentication =
                (JwtAuthenticationToken) config.jwtAuthenticationConverter().convert(jwt);

        assertEquals(2, authentication.getAuthorities().size());
        assertTrue(authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_USER")));
        assertTrue(authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_SUPPORT")));
    }
}
