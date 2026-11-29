package com.hc.crm.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hc.crm.common.BizException;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.security.*;
import com.hc.crm.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.stream.Collectors;

/** 基于用户-角色-菜单关系构建登录态。 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRoleMapper roleMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysMenuMapper menuMapper;
    private final JwtService jwtService;
    private final StringRedisTemplate redis;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Override
    public Map<String, Object> login(String username, String password) {
        SysUser user = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username).last("LIMIT 1"));
        if (user == null || !Integer.valueOf(1).equals(user.getStatus()) || !encoder.matches(password, user.getPassword())) throw new BizException(401, "用户名或密码错误");
        String jti = UUID.randomUUID().toString();
        String token = jwtService.create(user.getId(), user.getUsername(), jti);
        redis.opsForValue().set("crm:token:" + jti, user.getId().toString(), jwtService.ttl());
        LoginUser loginUser = loadUser(user.getId());
        return Map.of("token", token, "user", loginUser);
    }

    @Override
    public LoginUser loadUser(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null || !Integer.valueOf(1).equals(user.getStatus())) throw new BizException(401, "用户不存在或已停用");
        List<Long> roleIds = userRoleMapper.selectList(Wrappers.<SysUserRole>lambdaQuery().eq(SysUserRole::getUserId, userId)).stream().map(SysUserRole::getRoleId).toList();
        if (roleIds.isEmpty()) return new LoginUser(userId, user.getUsername(), user.getNickname(), Set.of(), "SELF");
        List<SysRole> roles = roleMapper.selectBatchIds(roleIds);
        String scope = "SELF";
        if (roles.stream().anyMatch(r -> "ALL".equals(r.getDataScope()))) scope = "ALL";
        else if (roles.stream().anyMatch(r -> "TEAM".equals(r.getDataScope()))) scope = "TEAM";
        List<Long> menuIds = roleMenuMapper.selectList(Wrappers.<SysRoleMenu>lambdaQuery().in(SysRoleMenu::getRoleId, roleIds)).stream().map(SysRoleMenu::getMenuId).distinct().toList();
        Set<String> permissions = menuIds.isEmpty() ? Set.of() : menuMapper.selectBatchIds(menuIds).stream().map(SysMenu::getCode).collect(Collectors.toSet());
        List<Long> teamIds = "TEAM".equals(scope) ? teamMemberIds(userId) : List.of();
        return new LoginUser(userId, user.getUsername(), user.getNickname(), permissions, scope, teamIds);
    }
    private List<Long> teamMemberIds(Long userId) {
        List<Long> result = new ArrayList<>(); result.add(userId);
        Deque<Long> queue = new ArrayDeque<>(); queue.add(userId);
        while (!queue.isEmpty()) {
            List<SysUser> children = userMapper.selectList(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getParentId, queue.poll()));
            for (SysUser child : children) if (!result.contains(child.getId())) { result.add(child.getId()); queue.add(child.getId()); }
        }
        return result;
    }

    @Override public void logout(String jti) { if (jti != null) redis.delete("crm:token:" + jti); }

    @Override public void changePassword(String oldPassword, String newPassword) {
        LoginUser current = AuthContext.get();
        SysUser user = userMapper.selectById(current.id());
        if (user == null) throw new BizException(401, "用户不存在");
        if (oldPassword == null || !encoder.matches(oldPassword, user.getPassword())) throw new BizException("当前密码不正确");
        if (newPassword == null || newPassword.length() < 8) throw new BizException("新密码至少 8 位");
        user.setPassword(encoder.encode(newPassword));
        userMapper.updateById(user);
    }
}
