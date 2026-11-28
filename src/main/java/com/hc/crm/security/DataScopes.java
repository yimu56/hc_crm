package com.hc.crm.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;

/** 将角色数据范围应用到负责人字段；内部 MCP 调用不经过此请求上下文。 */
public final class DataScopes {
    private DataScopes() {}
    public static <T> void apply(LambdaQueryWrapper<T> query, SFunction<T, ?> owner) {
        LoginUser user = AuthContext.current();
        if (user != null && "SELF".equals(user.dataScope())) query.eq(owner, user.id());
    }
    public static void verifyOwner(Long ownerId) {
        LoginUser user = AuthContext.current();
        if (user != null && "SELF".equals(user.dataScope()) && (ownerId == null || !user.id().equals(ownerId))) throw new com.hc.crm.common.BizException(403, "无权访问该数据");
    }
}
