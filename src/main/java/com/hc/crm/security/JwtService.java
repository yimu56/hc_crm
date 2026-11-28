package com.hc.crm.security;

import com.hc.crm.config.CrmProperties;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/** JWT 签发与校验，jti 同时写入 Redis 以支持注销。 */
@Service
public class JwtService {
    private final CrmProperties properties;
    private SecretKey key;
    public JwtService(CrmProperties properties) { this.properties = properties; }
    @PostConstruct void init() {
        byte[] bytes = properties.getJwt().getSecret().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) throw new IllegalStateException("JWT 密钥至少需要 32 字节");
        key = Keys.hmacShaKeyFor(bytes);
    }
    public String create(Long userId, String username, String jti) {
        long hours = properties.getJwt().getExpireHours();
        Date now = new Date();
        return Jwts.builder().id(jti).subject(String.valueOf(userId)).claim("username", username)
                .issuedAt(now).expiration(new Date(now.getTime() + Duration.ofHours(hours).toMillis())).signWith(key).compact();
    }
    public Claims parse(String token) { return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload(); }
    public Duration ttl() { return Duration.ofHours(properties.getJwt().getExpireHours()); }
}
