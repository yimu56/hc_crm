package com.hc.crm.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hc.crm.common.ApiResponse;
import com.hc.crm.security.*;
import com.hc.crm.service.AuthService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/** MVC 拦截器完成 Bearer JWT 鉴权和菜单权限校验。 */
@Component
@RequiredArgsConstructor
public class JwtInterceptor implements HandlerInterceptor {
    private final JwtService jwtService;
    private final AuthService authService;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    @Override public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        try {
            String header = request.getHeader("Authorization");
            if (header == null || !header.startsWith("Bearer ")) return deny(response, 401, "缺少访问令牌");
            Claims claims = jwtService.parse(header.substring(7));
            if (!Boolean.TRUE.equals(redis.hasKey("crm:token:" + claims.getId()))) return deny(response, 401, "登录状态已失效");
            LoginUser user = authService.loadUser(Long.valueOf(claims.getSubject()));
            if (handler instanceof HandlerMethod method) {
                RequirePermission required = method.getMethodAnnotation(RequirePermission.class);
                if (required == null) required = method.getBeanType().getAnnotation(RequirePermission.class);
                if (required != null && !user.permissions().contains(required.value())) return deny(response, 403, "缺少操作权限");
            }
            AuthContext.set(user);
            request.setAttribute("jti", claims.getId());
            return true;
        } catch (Exception e) {
            return deny(response, 401, "访问令牌无效或已过期");
        }
    }
    private boolean deny(HttpServletResponse response, int status, String message) throws Exception {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.fail(status, message)));
        return false;
    }
    @Override public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) { AuthContext.clear(); }
}
