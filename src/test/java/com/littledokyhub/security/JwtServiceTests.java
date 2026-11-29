package com.littledokyhub.security;

import static org.junit.jupiter.api.Assertions.*;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

class JwtServiceTests {
    private static final String SECRET = "secreto-solo-para-pruebas-littledokyhub-0123456789";
    private final UserDetails user = User.withUsername("cliente@test.pe").password("x").roles("CLIENTE").build();

    @Test
    void tokenValidoDevuelveElEmail() {
        JwtService jwt = new JwtService(SECRET, 60);
        assertEquals(Optional.of("cliente@test.pe"), jwt.extractUsername(jwt.generateToken(user)));
    }

    @Test
    void tokenExpiradoSeRechaza() {
        var key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        Date now = new Date();
        String expired = Jwts.builder().issuer("littledokyhub").subject(user.getUsername())
                .issuedAt(new Date(now.getTime() - 120_000))
                .expiration(new Date(now.getTime() - 60_000))
                .signWith(key, Jwts.SIG.HS256).compact();
        assertTrue(new JwtService(SECRET, 60).extractUsername(expired).isEmpty());
    }

    @Test
    void tokenFirmadoConOtraClaveSeRechaza() {
        String token = new JwtService("otra-clave-distinta-de-32-caracteres-min", 60).generateToken(user);
        assertTrue(new JwtService(SECRET, 60).extractUsername(token).isEmpty());
    }

    @Test
    void tokenManipuladoOBasuraSeRechaza() {
        JwtService jwt = new JwtService(SECRET, 60);
        String token = jwt.generateToken(user);
        assertTrue(jwt.extractUsername(token.substring(0, token.length() - 3) + "abc").isEmpty());
        assertTrue(jwt.extractUsername("no-es-un-jwt").isEmpty());
    }

    @Test
    void secretoCortoNoArranca() {
        assertThrows(IllegalStateException.class, () -> new JwtService("corto", 60));
    }

    @Test
    void vigenciaNoPositivaNoArranca() {
        assertThrows(IllegalStateException.class, () -> new JwtService(SECRET, 0));
    }
}
