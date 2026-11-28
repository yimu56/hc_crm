package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import jakarta.validation.constraints.*;
import lombok.*;

/** 销售线索。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_lead")
public class Lead extends BaseEntity {
    @NotBlank(message = "公司名称不能为空") private String companyName;
    private String contactName;
    private String phone;
    @Email(message = "邮箱格式不正确") private String email;
    private String sourceChannel;
    private String productInterest;
    private String intentionLevel;
    private String followStatus = "NEW";
    private Long ownerId;
    private Long convertedCustomerId;
}
