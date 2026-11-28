package com.hc.crm.security;

import com.hc.crm.config.CrmProperties;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;

/** 验证 JWT 签发解析和初始化管理员密码哈希。 */
class JwtServiceTest {
    @Test void tokenRoundTrip(){CrmProperties properties=new CrmProperties();properties.getJwt().setSecret("12345678901234567890123456789012");properties.getJwt().setExpireHours(2);JwtService service=new JwtService(properties);service.init();String token=service.create(1L,"admin","session-1");Claims claims=service.parse(token);assertEquals("1",claims.getSubject());assertEquals("session-1",claims.getId());}
    @Test void defaultAdminHashMatchesDocumentedPassword(){assertTrue(new BCryptPasswordEncoder().matches("admin123","$2a$10$4lqXVP3P.J9fFdSiq.c3gemsJEUnvJ7xSV/nFXIfg22zF60xfsxzC"));}
}
