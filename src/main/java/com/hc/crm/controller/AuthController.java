package com.hc.crm.controller;

import com.hc.crm.common.ApiResponse;
import com.hc.crm.security.AuthContext;
import com.hc.crm.security.LoginUser;
import com.hc.crm.service.AuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

/** 认证端点。 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    public record LoginRequest(@NotBlank(message = "用户名不能为空") String username, @NotBlank(message = "密码不能为空") String password) {}
    public record ChangePasswordRequest(@NotBlank(message = "当前密码不能为空") String oldPassword, @NotBlank(message = "新密码不能为空") String newPassword) {}
    @PostMapping("/login") public ApiResponse<Map<String, Object>> login(@Valid @RequestBody LoginRequest request) { return ApiResponse.ok(authService.login(request.username(), request.password())); }
    @GetMapping("/me") public ApiResponse<LoginUser> me() { return ApiResponse.ok(AuthContext.get()); }
    @PostMapping("/logout") public ApiResponse<Void> logout(@RequestAttribute(value = "jti", required = false) String jti) { authService.logout(jti); return ApiResponse.ok(); }
    @PostMapping("/change-password") public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) { authService.changePassword(request.oldPassword(), request.newPassword()); return ApiResponse.ok(); }
}
