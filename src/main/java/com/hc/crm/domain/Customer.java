package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

/** 客户主档。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_customer")
public class Customer extends BaseEntity {
    @NotBlank(message = "公司名称不能为空") private String companyName;
    private String industry;
    private String size;
    private String level;
    private String customerType;
    private String source;
    private String region;
    private Long ownerId;
    private String tags;
}
