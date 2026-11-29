package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.hc.crm.common.BaseEntity;
import lombok.*;

/** 系统用户，密码字段不进入 JSON 响应。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("sys_user")
public class SysUser extends BaseEntity {
    private String username;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) private String password;
    private String nickname;
    private Integer status = 1;
    private Long parentId;
}
