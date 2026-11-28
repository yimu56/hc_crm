package com.hc.crm.security;

/** 使用 ThreadLocal 保存单次请求的认证信息，请求结束后必须清理。 */
public final class AuthContext {
    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();
    private AuthContext() {}
    public static void set(LoginUser user) { HOLDER.set(user); }
    public static LoginUser current() { return HOLDER.get(); }
    public static LoginUser get() {
        LoginUser user = HOLDER.get();
        if (user == null) throw new com.hc.crm.common.BizException(401, "登录状态已失效");
        return user;
    }
    public static Long userId() { return get().id(); }
    public static void clear() { HOLDER.remove(); }
}
