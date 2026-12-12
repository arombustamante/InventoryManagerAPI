package com.arombustamante.inventorymanagerapi.service;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "dGVzdC1vbmx5LWtleS1kby1ub3QtdXNlLWluLXByb2R1Y3Rpb24hIQ==";
    private static final String OTHER_SECRET = "YW5vdGhlci10ZXN0LWtleS10aGF0LWlzLWxvbmctZW5vdWdoISE=";

    private final UserDetails admin = User.withUsername("admin@test.com")
            .password("ignored")
            .authorities("ADMIN")
            .build();

    @Test
    void generateToken_containsUsernameAndRoles() {
        JwtService jwtService = new JwtService(SECRET, 60_000);

        String token = jwtService.generateToken(admin);

        assertThat(jwtService.extractUsername(token)).isEqualTo("admin@test.com");
        assertThat(jwtService.extractRoles(token)).containsExactly("ADMIN");
    }

    @Test
    void tokenSignedWithAnotherKey_isRejected() {
        String foreignToken = new JwtService(OTHER_SECRET, 60_000).generateToken(admin);
        JwtService jwtService = new JwtService(SECRET, 60_000);

        assertThatThrownBy(() -> jwtService.extractUsername(foreignToken))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void expiredToken_isRejected() {
        JwtService jwtService = new JwtService(SECRET, -1_000);

        String token = jwtService.generateToken(admin);

        assertThatThrownBy(() -> jwtService.extractUsername(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void tokenWithoutRoles_returnsEmptyRoles() {
        JwtService jwtService = new JwtService(SECRET, 60_000);
        String token = Jwts.builder()
                .subject("admin@test.com")
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET)))
                .compact();

        assertThat(jwtService.extractRoles(token)).isEmpty();
    }

    @Test
    void malformedToken_isRejected() {
        JwtService jwtService = new JwtService(SECRET, 60_000);

        assertThatThrownBy(() -> jwtService.extractUsername("not-a-jwt"))
                .isInstanceOf(JwtException.class);
    }

}
