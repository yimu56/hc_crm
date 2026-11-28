package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.*;

/** 菜单与接口权限标识。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("sys_menu")
public class SysMenu extends BaseEntity {
    private String code;
    private String name;
    private String path;
    private Long parentId;
    private Integer sortOrder;
}
