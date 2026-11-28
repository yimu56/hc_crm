package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.*;

/** 角色及 ALL/SELF 数据权限。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("sys_role")
public class SysRole extends BaseEntity {
    private String code;
    private String name;
    private String dataScope = "SELF";
}
