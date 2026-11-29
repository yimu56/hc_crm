package com.hc.crm.security;

import java.util.List;
import java.util.Set;

/** 当前认证用户及其菜单权限、数据范围；teamIds 为 TEAM 数据范围下的可见成员（含自己）。 */
public record LoginUser(Long id, String username, String nickname, Set<String> permissions, String dataScope, List<Long> teamIds) {
    public LoginUser(Long id, String username, String nickname, Set<String> permissions, String dataScope) {
        this(id, username, nickname, permissions, dataScope, List.of());
    }
    public boolean isAdmin() { return "ALL".equals(dataScope) && permissions.contains("system:manage"); }
}
