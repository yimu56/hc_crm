package com.hc.crm.controller;

import com.hc.crm.common.BizException;
import com.hc.crm.domain.SysUser;
import com.hc.crm.repository.*;
import com.hc.crm.security.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.List;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** 验证系统管理读取权限、公开字典边界与用户选项字段收敛。 */
@ExtendWith(MockitoExtension.class)
class SystemControllerTest {
    @InjectMocks SystemController controller;
    @Mock SysUserMapper userMapper; @Mock SysRoleMapper roleMapper; @Mock SysMenuMapper menuMapper; @Mock SysConfigMapper configMapper;
    @Mock SysUserRoleMapper userRoleMapper; @Mock SysRoleMenuMapper roleMenuMapper; @Mock LeadFieldMappingMapper mappingMapper;
    @AfterEach void clearContext() { AuthContext.clear(); }

    @Test void rolesAndMenusRequireSystemManagePermission() throws Exception {
        assertEquals("system:manage", SystemController.class.getMethod("roles").getAnnotation(RequirePermission.class).value());
        assertEquals("system:manage", SystemController.class.getMethod("menus").getAnnotation(RequirePermission.class).value());
    }

    @Test void usersOnlyExposeOptions() {
        SysUser user = new SysUser(); user.setId(1L); user.setUsername("internal-name"); user.setNickname("管理员"); user.setStatus(1);
        when(userMapper.selectList(any())).thenReturn(List.of(user));
        List<SystemController.UserOption> result = controller.users().data();
        assertEquals(1, result.size()); assertEquals(1L, result.get(0).id()); assertEquals("管理员", result.get(0).nickname());
        assertEquals(2, SystemController.UserOption.class.getRecordComponents().length);
    }

    @Test void configsOnlyExposeWhitelistedTypesToSalesUsers() {
        AuthContext.set(new LoginUser(2L, "sales_a", "销售A", Set.of(), "SELF"));
        when(configMapper.selectList(any())).thenReturn(List.of());
        assertDoesNotThrow(() -> controller.configs("SALES_STAGE"));
        BizException privateType = assertThrows(BizException.class, () -> controller.configs("QUOTE_TEMPLATE"));
        assertEquals(403, privateType.getCode());
        BizException allTypes = assertThrows(BizException.class, () -> controller.configs(null));
        assertEquals(403, allTypes.getCode());
    }
}
