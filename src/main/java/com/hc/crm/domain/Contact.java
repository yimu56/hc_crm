package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import jakarta.validation.constraints.*;
import lombok.*;

/** 客户联系人及决策链角色。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_contact")
public class Contact extends BaseEntity {
    @NotNull(message = "客户不能为空") private Long customerId;
    @NotBlank(message = "联系人姓名不能为空") private String name;
    private String phone;
    @Email(message = "邮箱格式不正确") private String email;
    private String position;
    private String decisionLevel;
}
