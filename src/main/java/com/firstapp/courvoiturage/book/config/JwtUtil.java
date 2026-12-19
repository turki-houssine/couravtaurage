package com.firstapp.courvoiturage.book.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Map;

@Component

public class JwtUtil {
    @Value("${jwt.access-expiration-ms}")
    private long accessExpirationMs;

    // Clé de signature : lue depuis la config (variable d'environnement JWT_SECRET en production).
    // En local, si rien n'est défini, on garde l'ancienne clé pour ne pas casser les tokens existants.
    // ⚠️ Doit faire au moins 32 caractères.
    private final SecretKey key;

    public JwtUtil(@Value("${app.jwt.signing-key:monSuperSecretJWTCovoiturageAppKeyQuiFaitAuMoins32Caracteres}") String signingKey) {
        this.key = Keys.hmacShaKeyFor(signingKey.getBytes(StandardCharsets.UTF_8));
    }

    private static final long EXPIRATION = 86400000; // 24 heures

    public String genererToken(String email, String role) {
        String formattedRole = role.startsWith("ROLE_") ? role.toUpperCase() : "ROLE_" + role.toUpperCase();

        return Jwts.builder()
                .setSubject(email)
                .addClaims(Map.of("roles", List.of(formattedRole)))
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + EXPIRATION))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    public String extraireEmail(String token) {
        return extractAllClaims(token).getSubject();
    }

    @SuppressWarnings("unchecked")
    public List<String> extraireRoles(String token) {
        return extractAllClaims(token).get("roles", List.class);
    }

    public boolean validerToken(String token) {
        try {
            extractAllClaims(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
    public long getAccessExpirationMs() {
        return accessExpirationMs; // 👈 le champ, pas la méthode
    }
}