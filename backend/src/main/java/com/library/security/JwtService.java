package com.library.security;

import com.library.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import java.util.Set;

@Service
public class JwtService {

    private final JwtProperties jwtProperties;
    private final Environment environment;

    public JwtService(JwtProperties jwtProperties, Environment environment) {
        this.jwtProperties = jwtProperties;
        this.environment = environment;
    }

    @PostConstruct
    void validateProductionSecret() {
        if (environment != null && environment.acceptsProfiles(Profiles.of("prod"))) {
            String secret = jwtProperties.getSecret();
            if (secret == null || secret.trim().length() < 32
                    || secret.contains("replace_with")
                    || secret.contains("DefaultSuperSecret")) {
                throw new IllegalStateException(
                        "SECURITY ERROR: Strong JWT_SECRET (minimum 32 characters) must be configured in production profile!");
            }
        }
    }

    private SecretKey getSigningKey() {
        String secret = jwtProperties.getSecret();
        if (secret == null || secret.trim().length() < 32) {
            secret = "DefaultFallbackKeyForLibraryManagementSystemMinimum32Bytes!";
        }
        return Keys.hmacShaKeyFor(secret.trim().getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(String email, Set<String> roles, Long userId) {
        return generateToken(email, roles, userId, 1L);
    }

    public String generateToken(String email, Set<String> roles, Long userId, long tokenVersion) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + jwtProperties.getExpirationMs());
        return Jwts.builder()
                .subject(email)
                .claims(Map.of("roles", roles, "userId", userId, "ver", tokenVersion))
                .issuedAt(now)
                .expiration(expiry)
                .signWith(getSigningKey())
                .compact();
    }

    public String extractUsername(String token) {
        return extractAllClaims(token).getSubject();
    }

    public Long extractTokenVersion(String token) {
        Number ver = extractAllClaims(token).get("ver", Number.class);
        return ver != null ? ver.longValue() : null;
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        String username = extractUsername(token);
        if (!username.equalsIgnoreCase(userDetails.getUsername()) || isTokenExpired(token)) {
            return false;
        }
        if (userDetails instanceof SecurityUser secUser) {
            Long tokenVer = extractTokenVersion(token);
            return tokenVer != null && tokenVer.longValue() == secUser.getTokenVersion();
        }
        return true;
    }

    private boolean isTokenExpired(String token) {
        return extractAllClaims(token).getExpiration().before(new Date());
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
