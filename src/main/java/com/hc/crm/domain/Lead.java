package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import jakarta.validation.constraints.*;
import lombok.*;

/** 销售线索。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_lead")
public class Lead extends BaseEntity {
    @NotBlank(message = "公司名称不能为空") @Size(max = 200, message = "公司名称不能超过200字") private String companyName;
    @Size(max = 100, message = "联系人不能超过100字") private String contactName;
    @Size(max = 40, message = "电话不能超过40字") private String phone;
    @Size(max = 120, message = "邮箱不能超过120字") @Email(message = "邮箱格式不正确") private String email;
    private String sourceChannel;
    private String productInterest;
    private String intentionLevel;
    private String followStatus = "NEW";
    private Long ownerId;
    private Long convertedCustomerId;
}
