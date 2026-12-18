package com.eventqr.security;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    @Test
    void generateAndParseToken_shouldPreserveClaims() {
        JwtService jwtService = new JwtService("SuperSecretJwtKeyForTestingAtLeast32CharsLong!", 3600000L);

        String token = jwtService.generateToken(42L, "organizer@eventqr.vn", "ORGANIZER", "DTU Club");
        assertNotNull(token);

        Optional<AuthenticatedUser> parsed = jwtService.parseToken(token);
        assertTrue(parsed.isPresent());
        assertEquals(42L, parsed.get().userId());
        assertEquals("organizer@eventqr.vn", parsed.get().email());
        assertEquals("organizer", parsed.get().role());
        assertEquals("DTU Club", parsed.get().name());
        assertTrue(parsed.get().isOrganizer());
        assertFalse(parsed.get().isAdmin());
    }

    @Test
    void parseToken_whenTamperedOrInvalid_shouldReturnEmpty() {
        JwtService jwtService = new JwtService("short-secret", 3600000L);
        String token = jwtService.generateToken(1L, "u@e.com", "user", "User");

        assertTrue(jwtService.parseToken(token + "tampered").isEmpty());
        assertTrue(jwtService.parseToken("not.a.jwt").isEmpty());
        assertTrue(jwtService.parseToken("").isEmpty());
        assertTrue(jwtService.parseToken(null).isEmpty());
    }

    @Test
    void parseToken_whenExpired_shouldReturnEmpty() {
        JwtService expiredJwtService = new JwtService("SuperSecretJwtKeyForTestingAtLeast32CharsLong!", -1000L);
        String expiredToken = expiredJwtService.generateToken(1L, "u@e.com", "user", "User");

        assertTrue(expiredJwtService.parseToken(expiredToken).isEmpty());
    }
}
