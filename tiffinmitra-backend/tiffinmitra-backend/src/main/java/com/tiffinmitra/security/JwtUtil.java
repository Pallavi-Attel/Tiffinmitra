package com.tiffinmitra.security;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.SecretKey;
import java.util.Date;
@Component
public class JwtUtil {
    private final SecretKey key;
    public JwtUtil(@Value("${jwt.secret}") String secret) { key = Keys.hmacShaKeyFor(secret.getBytes()); }
    public String create(String email, String role) {
        return Jwts.builder().subject(email).claim("role", role)
            .expiration(new Date(System.currentTimeMillis() + 86_400_000L)).signWith(key).compact();
    }
    public Claims parse(String token) { return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload(); }
}
