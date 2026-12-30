package com.paisa.auth;

import com.paisa.config.PaisaProperties;
import com.paisa.user.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

/** Makes and checks the short-lived access token. */
@Service
public class JwtService {

    private static final long LIFETIME_MS = 15 * 60_000L;

    private final SecretKey key;

    public JwtService(PaisaProperties props) {
        byte[] secret;
        if (props.jwtSecret() == null || props.jwtSecret().isBlank()) {
            // No secret set: use a random one. People stay logged in because the refresh cookie gets them a new token.
            secret = new byte[48];
            new SecureRandom().nextBytes(secret);
        } else {
            secret = props.jwtSecret().getBytes(StandardCharsets.UTF_8);
            if (secret.length < 32) {
                throw new IllegalStateException("PAISA_JWT_SECRET must have at least 32 characters.");
            }
        }
        this.key = Keys.hmacShaKeyFor(secret);
    }

    public record TokenUser(Long id, String role) {
    }

    public String create(User user) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("role", user.getRole())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + LIFETIME_MS))
                .signWith(key)
                .compact();
    }

    public Optional<TokenUser> read(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            return Optional.of(new TokenUser(Long.valueOf(claims.getSubject()), claims.get("role", String.class)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
