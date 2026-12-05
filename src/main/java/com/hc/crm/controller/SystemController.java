package com.hc.crm.controller;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hc.crm.common.*;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.security.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.util.*;

/** 用户、角色、菜单和元数据配置 API。 */
@RestController @RequestMapping("/api/system") @RequiredArgsConstructor
public class SystemController {
    private final SysUserMapper userMapper;private final SysRoleMapper roleMapper;private final SysMenuMapper menuMapper;private final SysConfigMapper configMapper;
    private final SysUserRoleMapper userRoleMapper;private final SysRoleMenuMapper roleMenuMapper;private final LeadFieldMappingMapper mappingMapper;
    private final BCryptPasswordEncoder encoder=new BCryptPasswordEncoder();
    private static final Set<String> PUBLIC_DICT = Set.of("SALES_STAGE", "INTENTION_LEVEL", "LEAD_STATUS", "SOURCE_CHANNEL", "CUSTOMER_LEVEL", "DECISION_LEVEL");
    public record UserOption(Long id, String nickname) {}
    @GetMapping("/users") public ApiResponse<List<UserOption>> users(){return ApiResponse.ok(userMapper.selectList(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getStatus,1).orderByAsc(SysUser::getId)).stream().map(u->new UserOption(u.getId(),u.getNickname())).toList());}
    @GetMapping("/users/full") @RequirePermission("system:manage") public ApiResponse<List<SysUser>> usersFull(){return ApiResponse.ok(userMapper.selectList(Wrappers.<SysUser>lambdaQuery().orderByAsc(SysUser::getId)));}
    @PostMapping("/users") @RequirePermission("system:manage") public ApiResponse<SysUser> user(@RequestBody SysUser value){if(value.getId()==null){if(value.getPassword()==null||value.getPassword().length()<8)throw new BizException("初始密码至少 8 位");value.setPassword(encoder.encode(value.getPassword()));userMapper.insert(value);}else{value.setPassword(null);userMapper.updateById(value);}return ApiResponse.ok(value);}
    @PostMapping("/users/{userId}/roles/{roleId}") @RequirePermission("system:manage") public ApiResponse<Void> assignRole(@PathVariable Long userId,@PathVariable Long roleId){SysUserRole value=new SysUserRole();value.setUserId(userId);value.setRoleId(roleId);if(userRoleMapper.selectCount(Wrappers.<SysUserRole>lambdaQuery().eq(SysUserRole::getUserId,userId).eq(SysUserRole::getRoleId,roleId))==0)userRoleMapper.insert(value);return ApiResponse.ok();}
    @GetMapping("/roles") @RequirePermission("system:manage") public ApiResponse<List<SysRole>> roles(){return ApiResponse.ok(roleMapper.selectList(null));}
    @PostMapping("/roles") @RequirePermission("system:manage") public ApiResponse<SysRole> role(@RequestBody SysRole value){if(value.getId()==null)roleMapper.insert(value);else roleMapper.updateById(value);return ApiResponse.ok(value);}
    @GetMapping("/menus") @RequirePermission("system:manage") public ApiResponse<List<SysMenu>> menus(){return ApiResponse.ok(menuMapper.selectList(Wrappers.<SysMenu>lambdaQuery().orderByAsc(SysMenu::getSortOrder)));}
    @PostMapping("/roles/{roleId}/menus/{menuId}") @RequirePermission("system:manage") public ApiResponse<Void> assignMenu(@PathVariable Long roleId,@PathVariable Long menuId){SysRoleMenu value=new SysRoleMenu();value.setRoleId(roleId);value.setMenuId(menuId);if(roleMenuMapper.selectCount(Wrappers.<SysRoleMenu>lambdaQuery().eq(SysRoleMenu::getRoleId,roleId).eq(SysRoleMenu::getMenuId,menuId))==0)roleMenuMapper.insert(value);return ApiResponse.ok();}
    @GetMapping("/configs") public ApiResponse<List<SysConfig>> configs(@RequestParam(required=false)String type){
        LoginUser user=AuthContext.current();if(user==null)throw new BizException(401,"登录状态已失效");
        if(type==null||!PUBLIC_DICT.contains(type)){if(!user.isAdmin())throw new BizException(403,"缺少操作权限");}
        return ApiResponse.ok(configMapper.selectList(Wrappers.<SysConfig>lambdaQuery().eq(type!=null&&!type.isBlank(),SysConfig::getConfigType,type)
                .eq("SALES_STAGE".equals(type),SysConfig::getStatus,1)
                .orderByAsc(SysConfig::getConfigType).orderByAsc(SysConfig::getSortOrder)));
    }
    @PostMapping("/configs") @RequirePermission("system:manage") public ApiResponse<SysConfig> config(@RequestBody SysConfig value){if(value.getId()==null)configMapper.insert(value);else configMapper.updateById(value);return ApiResponse.ok(value);}
    @PostMapping("/lead-mappings") @RequirePermission("system:manage") public ApiResponse<LeadFieldMapping> mapping(@RequestBody LeadFieldMapping value){if(value.getId()==null)mappingMapper.insert(value);else mappingMapper.updateById(value);return ApiResponse.ok(value);}
}
