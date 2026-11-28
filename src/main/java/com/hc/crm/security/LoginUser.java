package com.hc.crm.security;

import java.util.Set;

/** 当前认证用户及其菜单权限、数据范围。 */
public record LoginUser(Long id, String username, String nickname, Set<String> permissions, String dataScope) {
    public boolean isAdmin() { return "ALL".equals(dataScope) && permissions.contains("system:manage"); }
}
