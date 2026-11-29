package com.hc.crm.service;

import com.hc.crm.security.LoginUser;
import java.util.Map;

/** 登录、用户权限加载与注销。 */
public interface AuthService {
    Map<String, Object> login(String username, String password);
    LoginUser loadUser(Long userId);
    void logout(String jti);
    void changePassword(String oldPassword, String newPassword);
}
