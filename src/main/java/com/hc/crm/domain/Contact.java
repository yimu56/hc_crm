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
    @NotBlank(message = "联系人姓名不能为空") @Size(max = 100, message = "联系人姓名不能超过100字") private String name;
    @Size(max = 40, message = "电话不能超过40字") private String phone;
    @Size(max = 120, message = "邮箱不能超过120字") @Email(message = "邮箱格式不正确") private String email;
    @Size(max = 100, message = "职位不能超过100字") private String position;
    @Size(max = 50, message = "决策层级不能超过50字") private String decisionLevel;
}
